package com.escaque.api

import com.escaque.api.dto.AnadirPuzzleRequest
import com.escaque.api.dto.LoginRequest
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ApiClientTest {

    private val server = MockWebServer()
    private var token: String? = null
    private var unauthorizedCalls = 0
    private lateinit var api: EscaqueApi

    /** Arranca un servidor falso antes de cada prueba. */
    @BeforeTest fun setUp() {
        server.start()
        api = ApiClient.create(server.url("/api/").toString(), { token }, { unauthorizedCalls++ })
    }

    /** Apaga el servidor falso. */
    @AfterTest fun tearDown() = server.shutdown()

    /** Prepara una respuesta JSON del servidor falso. */
    private fun json(code: Int, body: String) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    /** Comprueba que el login lee el token y el usuario. */
    @Test fun loginLeeElTokenYElUsuario() = runTest {
        server.enqueue(json(200, """{"token":"abc","usuario":{"id":1,"nombreUsuario":"raul","email":"r@e.es","nivel":7,"campoNuevo":1}}"""))
        val r = apiCall { api.login(LoginRequest("r@e.es", "Secreta123")) }
        assertIs<ApiResult.Ok<*>>(r)
        val auth = r.getOrNull()!!
        assertEquals("abc", auth.token)
        assertEquals(7, auth.usuario.nivel)
        val req = server.takeRequest()
        assertEquals("/api/auth/login", req.path)
        assertNull(req.getHeader("Authorization"))
    }

    /** Comprueba que se manda el token y se lee una página. */
    @Test fun mandaElTokenYLeeLaPagina() = runTest {
        token = "jwt"
        server.enqueue(json(200, """{"content":[{"id":5,"nombre":"Mates en 1","numPuzzles":120,"resueltos":null,"fenPortada":"8/8/8/8/8/8/8/K6k w - - 0 1"}],"number":0,"size":20,"totalElements":1,"totalPages":1}"""))
        val page = api.colecciones(texto = "mate")
        assertEquals("Mates en 1", page.content.single().nombre)
        assertNull(page.content.single().resueltos)
        assertEquals(true, page.esUltima)
        val req = server.takeRequest()
        assertEquals("Bearer jwt", req.getHeader("Authorization"))
        assertEquals("/api/colecciones?texto=mate&page=0&size=20", req.path)
    }

    /** Comprueba que un 400 trae los errores por campo. */
    @Test fun errorDeValidacionConCampos() = runTest {
        token = "jwt"
        server.enqueue(json(400, """{"status":400,"title":"Datos no validos","errores":{"orden":"debe ser mayor o igual que 1"}}"""))
        val r = apiCall { api.anadirPuzzle(3, AnadirPuzzleRequest(puzzleId = 9, orden = 0)) }
        val error = (r as ApiResult.Fail).error
        assertIs<ApiError.Validation>(error)
        assertEquals("debe ser mayor o igual que 1", error.fields["orden"])
    }

    /** Comprueba que un duplicado da conflicto. */
    @Test fun duplicadoDa409() = runTest {
        server.enqueue(json(409, """{"status":409,"detail":"El puzzle ya esta en la coleccion"}"""))
        val r = apiCall { api.anadirPuzzle(3, AnadirPuzzleRequest(puzzleId = 9)) }
        assertEquals(ApiError.Conflict("El puzzle ya esta en la coleccion"), (r as ApiResult.Fail).error)
    }

    /** Comprueba el borrado sin cuerpo y el aviso de token caducado. */
    @Test fun borrarSinCuerpoYTokenCaducado() = runTest {
        token = "jwt"
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(json(401, ""))
        assertIs<ApiResult.Ok<Unit>>(apiCallNoBody { api.borrarColeccion(3) })
        val r = apiCallNoBody { api.quitarPuzzle(3, 9) }
        assertEquals(ApiError.Unauthorized, (r as ApiResult.Fail).error)
        assertEquals(1, unauthorizedCalls)
    }

    /** Comprueba que sin servidor el error es de red. */
    @Test fun sinServidorEsErrorDeRed() = runTest {
        server.shutdown()
        val r = apiCall { api.temas() }
        assertEquals(ApiError.Network, (r as ApiResult.Fail).error)
    }
}
