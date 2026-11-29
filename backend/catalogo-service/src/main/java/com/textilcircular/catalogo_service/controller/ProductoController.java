package com.textilcircular.catalogo_service.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.textilcircular.catalogo_service.dto.DatosSociaDTO;
import com.textilcircular.catalogo_service.dto.ProductoRequestDTO;
import com.textilcircular.catalogo_service.dto.ProductoResponseDTO;
import com.textilcircular.catalogo_service.security.JwtService;
import com.textilcircular.catalogo_service.service.ProductoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
@Tag(name = "Catálogo", description = "Prendas publicadas por las socias")
public class ProductoController {

    private final ProductoService service;
    private final JwtService jwt;

    @GetMapping
    @Operation(summary = "Listar o buscar prendas", description = "Sin parámetros retorna todo el catálogo (más recientes primero). Filtra por categoría y/o texto en título, socia o material.")
    @ApiResponse(responseCode = "200", description = "Lista de prendas")
    public ResponseEntity<List<ProductoResponseDTO>> buscar(
            @Parameter(description = "Categoría (\"Todas\" o vacío = sin filtro)", example = "Bolsos")
            @RequestParam(required = false) String category,
            @Parameter(description = "Texto a buscar", example = "denim")
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(service.buscar(category, q));
    }

    @GetMapping("/categorias")
    @Operation(summary = "Listar categorías válidas")
    @ApiResponse(responseCode = "200", description = "Categorías del catálogo")
    public ResponseEntity<List<String>> categorias() {
        return ResponseEntity.ok(service.categorias());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener detalle de una prenda")
    @ApiResponse(responseCode = "200", description = "Prenda encontrada")
    @ApiResponse(responseCode = "404", description = "Prenda no encontrada")
    public ResponseEntity<ProductoResponseDTO> obtener(
            @Parameter(description = "ID de la prenda", example = "1", required = true)
            @PathVariable Long id) {
        return ResponseEntity.ok(service.obtenerPorId(id));
    }

    @GetMapping("/socia/{partnerId}")
    @Operation(summary = "Prendas de una socia", description = "Usado por la pantalla Mi Taller.")
    @ApiResponse(responseCode = "200", description = "Prendas de la socia")
    public ResponseEntity<List<ProductoResponseDTO>> obtenerPorSocia(
            @Parameter(description = "ID de la socia", example = "1", required = true)
            @PathVariable Long partnerId) {
        return ResponseEntity.ok(service.obtenerPorSocia(partnerId));
    }

    @DeleteMapping("/socia/{partnerId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Eliminar todas las prendas de la socia", description = "Lo usa usuarios-service antes de eliminar una cuenta, reenviando el token de la socia.")
    @ApiResponse(responseCode = "204", description = "Prendas eliminadas (o no tenía)")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "Las prendas son de otra socia")
    public ResponseEntity<Void> eliminarDeSocia(
            @Parameter(description = "ID de la socia", example = "1", required = true) @PathVariable Long partnerId,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        service.eliminarDeSocia(partnerId, jwt.sociaAutenticada(authorization));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/socia/{partnerId}/datos")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Actualizar nombre y comuna de la socia en sus prendas", description = "Lo usa usuarios-service cuando la socia edita su perfil.")
    @ApiResponse(responseCode = "204", description = "Prendas actualizadas")
    @ApiResponse(responseCode = "400", description = "Datos inválidos")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "Las prendas son de otra socia")
    public ResponseEntity<Void> actualizarDatosSocia(
            @Parameter(description = "ID de la socia", example = "1", required = true) @PathVariable Long partnerId,
            @Valid @RequestBody DatosSociaDTO datos,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        service.actualizarDatosSocia(partnerId, datos, jwt.sociaAutenticada(authorization));
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Publicar una prenda", description = "Requiere token. partnerId debe ser el de la socia autenticada. Valida los datos y consulta usuarios-service para verificar que la socia exista y copiar su nombre y comuna.")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "partnerId no corresponde a la socia autenticada")
    @ApiResponse(responseCode = "201", description = "Prenda publicada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o la socia no existe")
    @ApiResponse(responseCode = "503", description = "usuarios-service no está disponible")
    public ResponseEntity<ProductoResponseDTO> publicar(@Valid @RequestBody ProductoRequestDTO dto,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Long socia = jwt.sociaAutenticada(authorization);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.publicar(dto, socia, authorization));
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Editar una prenda propia")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "La prenda es de otra socia")
    @ApiResponse(responseCode = "200", description = "Prenda actualizada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos o la socia no existe")
    @ApiResponse(responseCode = "404", description = "Prenda no encontrada")
    public ResponseEntity<ProductoResponseDTO> actualizar(
            @Parameter(description = "ID de la prenda", example = "1", required = true)
            @PathVariable Long id,
            @Valid @RequestBody ProductoRequestDTO dto,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Long socia = jwt.sociaAutenticada(authorization);
        return ResponseEntity.ok(service.actualizar(id, dto, socia, authorization));
    }

    @DeleteMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Eliminar una prenda propia")
    @ApiResponse(responseCode = "401", description = "Sin token o token inválido")
    @ApiResponse(responseCode = "403", description = "La prenda es de otra socia")
    @ApiResponse(responseCode = "204", description = "Prenda eliminada")
    @ApiResponse(responseCode = "404", description = "Prenda no encontrada")
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "ID de la prenda", example = "1", required = true)
            @PathVariable Long id,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        service.eliminar(id, jwt.sociaAutenticada(authorization));
        return ResponseEntity.noContent().build();
    }

    @SecurityRequirement(name = "bearerAuth")
    @PostMapping(value = "/{id}/imagen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir la foto de una prenda", description = "Multipart con el campo \"imagen\" (JPG, PNG o WEBP, máx. 5 MB). Reemplaza la foto anterior.")
    @ApiResponse(responseCode = "200", description = "Foto guardada")
    @ApiResponse(responseCode = "400", description = "Archivo vacío o formato no permitido")
    @ApiResponse(responseCode = "404", description = "Prenda no encontrada")
    @ApiResponse(responseCode = "413", description = "La foto supera los 5 MB")
    public ResponseEntity<ProductoResponseDTO> subirImagen(
            @PathVariable Long id,
            @RequestPart("imagen") MultipartFile imagen,
            @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ResponseEntity.ok(service.subirImagen(id, imagen, jwt.sociaAutenticada(authorization)));
    }

    @GetMapping("/{id}/imagen")
    @Operation(summary = "Descargar la foto de una prenda")
    @ApiResponse(responseCode = "200", description = "Bytes de la imagen")
    @ApiResponse(responseCode = "404", description = "Prenda no encontrada o sin foto")
    public ResponseEntity<byte[]> obtenerImagen(@PathVariable Long id) {
        ProductoService.Imagen imagen = service.obtenerImagen(id);
        return ResponseEntity.ok()
                // La URL lleva ?v=<versión>: una foto nueva cambia la URL, así que se puede guardar en caché
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
                .contentType(MediaType.parseMediaType(imagen.contentType()))
                .body(imagen.datos());
    }
}
