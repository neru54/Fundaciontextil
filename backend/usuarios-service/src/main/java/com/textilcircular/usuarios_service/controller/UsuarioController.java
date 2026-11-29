package com.textilcircular.usuarios_service.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

import com.textilcircular.common.error.AccesoDenegadoException;
import com.textilcircular.usuarios_service.client.CatalogoClient;
import com.textilcircular.usuarios_service.dto.ActualizarUsuarioRequestDTO;
import com.textilcircular.usuarios_service.dto.LoginRequestDTO;
import com.textilcircular.usuarios_service.dto.RegistroRequestDTO;
import com.textilcircular.usuarios_service.dto.SesionResponseDTO;
import com.textilcircular.usuarios_service.dto.UsuarioResponseDTO;
import com.textilcircular.usuarios_service.security.JwtService;
import com.textilcircular.usuarios_service.service.UsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Registro y login son públicos y devuelven el token de sesión.
 * El resto exige "Authorization: Bearer <token>" y que el token sea de la misma socia (si no, 401/403).
 * No existe un listado de socias: expondría RUT, correo y teléfono de todas.
 *
 * Editar o eliminar la cuenta también afecta a catalogo-service, que guarda copiados el nombre y la comuna
 * de la socia en sus prendas. El controlador coordina ambos pasos fuera de la transacción de la base,
 * para no tener una conexión ocupada mientras espera la respuesta HTTP del catálogo.
 */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Usuarios", description = "Registro, inicio de sesión y perfil de socias")
public class UsuarioController {

    private static final String SOLO_PROPIO_PERFIL = "Solo puedes acceder a tu propio perfil";

    private final UsuarioService service;
    private final JwtService jwt;
    private final CatalogoClient catalogo;

    @PostMapping("/registro")
    @Operation(summary = "Registrar una socia", description = "Crea una cuenta validando RUT, correo, celular y contraseña. Correo y RUT deben ser únicos. Devuelve el token de sesión.")
    @ApiResponse(responseCode = "201", description = "Socia registrada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (detalle por campo en fieldErrors)")
    @ApiResponse(responseCode = "409", description = "El correo o el RUT ya están registrados")
    public ResponseEntity<SesionResponseDTO> registrar(@Valid @RequestBody RegistroRequestDTO dto) {
        UsuarioResponseDTO socia = service.registrar(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(new SesionResponseDTO(socia, jwt.emitir(socia.getId())));
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión", description = "Valida correo y contraseña y retorna los datos de la socia con su token de sesión.")
    @ApiResponse(responseCode = "200", description = "Credenciales correctas")
    @ApiResponse(responseCode = "401", description = "Correo o contraseña incorrectos")
    public ResponseEntity<SesionResponseDTO> login(@Valid @RequestBody LoginRequestDTO dto) {
        UsuarioResponseDTO socia = service.login(dto);
        return ResponseEntity.ok(new SesionResponseDTO(socia, jwt.emitir(socia.getId())));
    }

    @GetMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Obtener el perfil propio", description = "También lo usa catalogo-service (reenviando el token) para validar a la socia al publicar.")
    @ApiResponse(responseCode = "200", description = "Socia encontrada")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "El perfil es de otra socia")
    @ApiResponse(responseCode = "404", description = "Socia no encontrada")
    public ResponseEntity<UsuarioResponseDTO> obtener(
            @Parameter(description = "ID de la socia", example = "1", required = true) @PathVariable Long id,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AccesoDenegadoException.siNoEsDuena(jwt.sociaAutenticada(authorization), id, SOLO_PROPIO_PERFIL);
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualizar el perfil propio")
    @ApiResponse(responseCode = "200", description = "Perfil actualizado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "El perfil es de otra socia")
    @ApiResponse(responseCode = "409", description = "El correo ya está en uso por otra socia")
    public ResponseEntity<UsuarioResponseDTO> actualizar(
            @Parameter(description = "ID de la socia", example = "1", required = true) @PathVariable Long id,
            @Valid @RequestBody ActualizarUsuarioRequestDTO dto,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AccesoDenegadoException.siNoEsDuena(jwt.sociaAutenticada(authorization), id, SOLO_PROPIO_PERFIL);
        UsuarioResponseDTO actualizada = service.actualizar(id, dto);
        // Mejor esfuerzo: si el catálogo no responde, el perfil igual queda guardado. Las prendas se ponen
        // al día cuando la socia vuelva a editar alguna (al editar se copian de nuevo nombre y comuna).
        try {
            catalogo.actualizarDatosSocia(id, actualizada.getName(), actualizada.getComuna(), authorization);
        } catch (RestClientException e) {
            log.warn("No se pudo actualizar el nombre/comuna de la socia {} en el catálogo: {}", id, e.getMessage());
        }
        return ResponseEntity.ok(actualizada);
    }

    @DeleteMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Eliminar la cuenta propia")
    @ApiResponse(responseCode = "204", description = "Socia eliminada (junto con sus prendas del catálogo)")
    @ApiResponse(responseCode = "503", description = "El catálogo no respondió: la cuenta no se eliminó")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "La cuenta es de otra socia")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID de la socia", example = "1", required = true) @PathVariable Long id,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        AccesoDenegadoException.siNoEsDuena(jwt.sociaAutenticada(authorization), id, SOLO_PROPIO_PERFIL);
        // Primero las prendas: si el catálogo no responde (503), la cuenta NO se elimina,
        // así nunca quedan prendas huérfanas de una socia que ya no existe
        catalogo.eliminarPrendasDe(id, authorization);
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
