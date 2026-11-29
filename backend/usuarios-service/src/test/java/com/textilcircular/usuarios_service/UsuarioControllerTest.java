package com.textilcircular.usuarios_service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

import com.textilcircular.usuarios_service.client.CatalogoClient;
import com.textilcircular.usuarios_service.controller.UsuarioController;
import com.textilcircular.usuarios_service.dto.ActualizarUsuarioRequestDTO;
import com.textilcircular.usuarios_service.dto.UsuarioResponseDTO;
import com.textilcircular.common.error.ServicioNoDisponibleException;
import com.textilcircular.usuarios_service.security.JwtService;
import com.textilcircular.usuarios_service.service.UsuarioService;

/** Coordinación entre usuarios-service y catalogo-service al editar o eliminar una cuenta (R5). */
@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioService service;
    @Mock
    private CatalogoClient catalogo;

    private final JwtService jwt = new JwtService("secreto-de-prueba-de-al-menos-32-bytes!!", 168);

    private UsuarioController controller() {
        return new UsuarioController(service, jwt, catalogo);
    }

    private String token(long socia) {
        return "Bearer " + jwt.emitir(socia);
    }

    @Test
    void eliminarCuentaBorraPrimeroLasPrendasYDespuesLaSocia() {
        String auth = token(1);

        controller().eliminar(1L, auth);

        InOrder orden = inOrder(catalogo, service);
        orden.verify(catalogo).eliminarPrendasDe(1L, auth);
        orden.verify(service).eliminar(1L);
    }

    @Test
    void siElCatalogoNoRespondeLaCuentaNoSeElimina() {
        String auth = token(1);
        doThrow(new ServicioNoDisponibleException("catálogo caído")).when(catalogo).eliminarPrendasDe(1L, auth);

        assertThrows(ServicioNoDisponibleException.class, () -> controller().eliminar(1L, auth));

        verify(service, never()).eliminar(any());
    }

    @Test
    void editarPerfilAvisaAlCatalogoYSiFallaIgualGuardaElPerfil() {
        String auth = token(1);
        ActualizarUsuarioRequestDTO dto = new ActualizarUsuarioRequestDTO("Valentina Rojas", "v@tc.cl", "+56912345678", "Ñuñoa", "Taller");
        UsuarioResponseDTO guardada = new UsuarioResponseDTO(1L, "Valentina Rojas", "11111111-1", "v@tc.cl", "+56912345678", "Ñuñoa", "Taller", "TC-001");
        when(service.actualizar(1L, dto)).thenReturn(guardada);
        doThrow(new ResourceAccessException("timeout")).when(catalogo).actualizarDatosSocia(1L, "Valentina Rojas", "Ñuñoa", auth);

        var respuesta = controller().actualizar(1L, dto, auth);

        assertEquals(200, respuesta.getStatusCode().value());
        assertEquals("Ñuñoa", respuesta.getBody().getComuna());
        verify(catalogo).actualizarDatosSocia(1L, "Valentina Rojas", "Ñuñoa", auth);
    }
}
