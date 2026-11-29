package com.textilcircular.usuarios_service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.textilcircular.usuarios_service.dto.LoginRequestDTO;
import com.textilcircular.usuarios_service.dto.RegistroRequestDTO;
import com.textilcircular.usuarios_service.dto.UsuarioResponseDTO;
import com.textilcircular.usuarios_service.exception.CredencialesInvalidasException;
import com.textilcircular.usuarios_service.exception.DatoDuplicadoException;
import com.textilcircular.usuarios_service.exception.UsuarioNoEncontradoException;
import com.textilcircular.usuarios_service.model.Usuario;
import com.textilcircular.usuarios_service.repository.UsuarioRepository;
import com.textilcircular.usuarios_service.service.UsuarioService;
import com.textilcircular.usuarios_service.validation.RutUtils;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UsuarioService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(repository, passwordEncoder);
    }

    private RegistroRequestDTO registroValido() {
        return new RegistroRequestDTO("Ana Rojas", "12.345.678-5", " Ana@Correo.cl ",
                "+56 9 8765 4321", "Recoleta", "Taller Hilos del Norte", "costura2026");
    }

    @Test
    void registrarNormalizaDatosYNoGuardaLaContrasenaEnTextoPlano() {
        when(repository.saveAndFlush(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(7L);
            assertEquals("ana@correo.cl", u.getEmail());
            assertEquals("12345678-5", u.getRut());
            assertEquals("+56987654321", u.getPhone());
            assertFalse(u.getPasswordHash().contains("costura2026"));
            assertTrue(passwordEncoder.matches("costura2026", u.getPasswordHash()));
            return u;
        });

        UsuarioResponseDTO dto = service.registrar(registroValido());

        assertEquals(7L, dto.getId());
        assertEquals("TC-007", dto.getMemberCode());
    }

    @Test
    void registrarRechazaCorreoDuplicado() {
        when(repository.existsByEmail("ana@correo.cl")).thenReturn(true);

        DatoDuplicadoException e = assertThrows(DatoDuplicadoException.class,
                () -> service.registrar(registroValido()));

        assertEquals("email", e.getCampo());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void registrarRechazaRutDuplicado() {
        when(repository.existsByRut("12345678-5")).thenReturn(true);

        DatoDuplicadoException e = assertThrows(DatoDuplicadoException.class,
                () -> service.registrar(registroValido()));

        assertEquals("rut", e.getCampo());
    }

    @Test
    void registroSimultaneoConMismoCorreoResponde409YNo500() {
        // Ambos pasan el existsBy...; el segundo choca con el UNIQUE de la base al guardar
        when(repository.saveAndFlush(any(Usuario.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        assertThrows(DatoDuplicadoException.class, () -> service.registrar(registroValido()));
    }

    @Test
    void loginCorrecto() {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setEmail("valentina@textilcircular.cl");
        u.setPasswordHash(passwordEncoder.encode("telar2026"));
        when(repository.findByEmail("valentina@textilcircular.cl")).thenReturn(Optional.of(u));

        UsuarioResponseDTO dto = service.login(new LoginRequestDTO("Valentina@TextilCircular.cl", "telar2026"));

        assertEquals(1L, dto.getId());
    }

    @Test
    void loginConContrasenaIncorrecta() {
        Usuario u = new Usuario();
        u.setPasswordHash(passwordEncoder.encode("telar2026"));
        when(repository.findByEmail("valentina@textilcircular.cl")).thenReturn(Optional.of(u));

        assertThrows(CredencialesInvalidasException.class,
                () -> service.login(new LoginRequestDTO("valentina@textilcircular.cl", "otra1234")));
    }

    @Test
    void obtenerPorIdInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(UsuarioNoEncontradoException.class, () -> service.obtenerPorId(99L));
    }

    @Test
    void validacionDeRut() {
        assertTrue(RutUtils.esValido("12.345.678-5"));
        assertTrue(RutUtils.esValido("11111111-1"));
        assertFalse(RutUtils.esValido("12.345.678-9"));
        assertFalse(RutUtils.esValido("abc"));
    }
}
