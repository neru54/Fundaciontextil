package com.textilcircular.catalogo_service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.textilcircular.catalogo_service.client.UsuarioClient;
import com.textilcircular.catalogo_service.client.UsuarioDTO;
import com.textilcircular.catalogo_service.dto.DatosSociaDTO;
import com.textilcircular.catalogo_service.dto.ProductoRequestDTO;
import com.textilcircular.catalogo_service.dto.ProductoResponseDTO;
import com.textilcircular.common.error.AccesoDenegadoException;
import com.textilcircular.catalogo_service.exception.CampoInvalidoException;
import com.textilcircular.catalogo_service.exception.ProductoNoEncontradoException;
import com.textilcircular.catalogo_service.exception.SociaNoEncontradaException;
import com.textilcircular.catalogo_service.model.Producto;
import com.textilcircular.catalogo_service.repository.ProductoImagenRepository;
import com.textilcircular.catalogo_service.repository.ProductoRepository;
import com.textilcircular.catalogo_service.service.ProductoService;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock
    private ProductoRepository repository;

    @Mock
    private UsuarioClient usuarioClient;

    @Mock
    private ProductoImagenRepository imagenRepository;

    @InjectMocks
    private ProductoService service;

    /** Inicio real de un archivo JPEG (FF D8 FF E0 ...). */
    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 0x4A, 0x46 };
    private static final byte[] PNG = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0 };
    private static final byte[] WEBP = { 0x52, 0x49, 0x46, 0x46, 1, 2, 3, 4, 0x57, 0x45, 0x42, 0x50, 0 };

    private static final String TOKEN = "Bearer token-de-la-socia-1";

    private ProductoRequestDTO request(String categoria) {
        ProductoRequestDTO dto = new ProductoRequestDTO();
        dto.setTitle(" Chaleco de Lana ");
        dto.setPrice(24990);
        dto.setCategory(categoria);
        dto.setPartnerId(1L);
        dto.setEcoTag("Lana Reciclada");
        return dto;
    }

    @Test
    void publicarCopiaDatosDeLaSociaYAplicaValoresPorDefecto() {
        when(usuarioClient.obtenerSocia(1L, TOKEN)).thenReturn(new UsuarioDTO(1L, "Valentina Silva", "Conchalí"));
        when(repository.save(any(Producto.class))).thenAnswer(inv -> {
            Producto p = inv.getArgument(0);
            p.setId(10L);
            return p;
        });

        ProductoResponseDTO dto = service.publicar(request("Chaquetas"), 1L, TOKEN);

        assertEquals(10L, dto.getId());
        assertEquals("Chaleco de Lana", dto.getTitle());
        assertEquals("Valentina Silva", dto.getPartnerName());
        assertEquals("Conchalí", dto.getPartnerComuna());
        assertEquals(0.9, dto.getKgSaved());
        assertEquals(10000, dto.getLitersWater());
        assertEquals(0xFF00A896L, dto.getColorHex());
        assertNull(dto.getImageUrl());
    }

    @Test
    void publicarConCategoriaInvalidaNoConsultaUsuarios() {
        CampoInvalidoException e = assertThrows(CampoInvalidoException.class,
                () -> service.publicar(request("Zapatos"), 1L, TOKEN));

        assertEquals("category", e.getCampo());
        verifyNoInteractions(usuarioClient);
        verify(repository, never()).save(any());
    }

    @Test
    void publicarConSociaInexistente() {
        when(usuarioClient.obtenerSocia(1L, TOKEN)).thenThrow(new SociaNoEncontradaException("No existe"));

        assertThrows(SociaNoEncontradaException.class, () -> service.publicar(request("Bolsos"), 1L, TOKEN));
        verify(repository, never()).save(any());
    }

    @Test
    void publicarParaOtraSociaEs403YNoConsultaUsuarios() {
        // La socia 2 intenta publicar en el taller de la socia 1
        assertThrows(AccesoDenegadoException.class, () -> service.publicar(request("Bolsos"), 2L, TOKEN));
        verifyNoInteractions(usuarioClient);
        verify(repository, never()).save(any());
    }

    @Test
    void editarPrendaAjenaEs403() {
        when(repository.findById(5L)).thenReturn(Optional.of(prendaDe(1L)));

        assertThrows(AccesoDenegadoException.class, () -> service.actualizar(5L, request("Bolsos"), 2L, TOKEN));
        verify(repository, never()).save(any());
    }

    @Test
    void noSePuedeTraspasarUnaPrendaAOtraSocia() {
        when(repository.findById(5L)).thenReturn(Optional.of(prendaDe(1L)));
        ProductoRequestDTO dto = request("Bolsos");
        dto.setPartnerId(2L);

        assertThrows(AccesoDenegadoException.class, () -> service.actualizar(5L, dto, 1L, TOKEN));
    }

    @Test
    void eliminarPrendaAjenaEs403YPropiaSeElimina() {
        Producto propia = prendaDe(1L);
        when(repository.findById(5L)).thenReturn(Optional.of(propia));

        assertThrows(AccesoDenegadoException.class, () -> service.eliminar(5L, 2L));
        verify(repository, never()).delete(any());

        service.eliminar(5L, 1L);
        verify(repository).delete(propia);
    }

    @Test
    void laFotoSeGuardaEnSuPropiaTablaYSeBorraConLaPrenda() throws Exception {
        Producto p = prendaDe(1L);
        when(repository.findById(5L)).thenReturn(Optional.of(p));
        when(repository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        byte[] bytes = JPEG;

        service.subirImagen(5L, new MockMultipartFile("imagen", "a.jpg", "image/jpeg", bytes), 1L);
        verify(imagenRepository).save(argThat(i -> i.getProductoId() == 5L && Arrays.equals(i.getDatos(), bytes)));

        service.eliminar(5L, 1L);
        verify(imagenRepository).deleteById(5L);
    }

    @Test
    void fotoDePrendaSinFotoEs404() {
        when(repository.findById(5L)).thenReturn(Optional.of(prendaDe(1L)));
        when(imagenRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ProductoNoEncontradoException.class, () -> service.obtenerImagen(5L));
    }

    @Test
    void cadaFotoNuevaCambiaLaUrlParaQueNoSeVeaLaAnteriorEnCache() throws Exception {
        Producto p = prendaDe(1L);
        when(repository.findById(5L)).thenReturn(Optional.of(p));
        when(repository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        MockMultipartFile foto = new MockMultipartFile("imagen", "a.jpg", "image/jpeg", JPEG);

        String primera = service.subirImagen(5L, foto, 1L).getImageUrl();
        Thread.sleep(5);
        String segunda = service.subirImagen(5L, foto, 1L).getImageUrl();

        assertTrue(primera.startsWith("/api/productos/5/imagen?v="));
        assertNotEquals(primera, segunda);
    }

    @Test
    void laFotoSeValidaPorSuContenidoYNoPorElTipoDeclarado() {
        when(repository.findById(5L)).thenReturn(Optional.of(prendaDe(1L)));
        when(repository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        // Un texto que dice ser JPEG se rechaza
        MockMultipartFile falso = new MockMultipartFile("imagen", "a.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes());
        CampoInvalidoException e = assertThrows(CampoInvalidoException.class, () -> service.subirImagen(5L, falso, 1L));
        assertEquals("imagen", e.getCampo());

        // Un PNG que llega como "image/jpeg" se guarda con su tipo real
        MockMultipartFile png = new MockMultipartFile("imagen", "a.jpg", "image/jpeg", PNG);
        service.subirImagen(5L, png, 1L);
        verify(repository).save(argThat(p -> "image/png".equals(p.getImageContentType())));
    }

    @Test
    void firmasDeImagenReconocidas() {
        assertEquals("image/jpeg", ProductoService.tipoDeImagen(JPEG));
        assertEquals("image/png", ProductoService.tipoDeImagen(PNG));
        assertEquals("image/webp", ProductoService.tipoDeImagen(WEBP));
        assertNull(ProductoService.tipoDeImagen(new byte[] { 0x47, 0x49, 0x46, 0x38 })); // GIF: no permitido
        assertNull(ProductoService.tipoDeImagen(new byte[] { (byte) 0xFF }));             // archivo truncado
        assertNull(ProductoService.tipoDeImagen(new byte[0]));
    }

    @Test
    void eliminarLasPrendasDeLaSociaBorraTambienSusFotos() {
        Producto a = prendaDe(1L);
        Producto b = prendaDe(1L);
        b.setId(6L);
        when(repository.findByPartnerIdOrderByCreatedAtDescIdAsc(1L)).thenReturn(List.of(a, b));

        assertEquals(2, service.eliminarDeSocia(1L, 1L));

        verify(imagenRepository).deleteAllById(List.of(5L, 6L));
        verify(repository).deleteAll(List.of(a, b));
    }

    @Test
    void nadiePuedeBorrarNiCambiarLosDatosDeOtroTaller() {
        assertThrows(AccesoDenegadoException.class, () -> service.eliminarDeSocia(1L, 2L));
        assertThrows(AccesoDenegadoException.class,
                () -> service.actualizarDatosSocia(1L, new DatosSociaDTO("Otra", "Maipú"), 2L));
        verify(repository, never()).deleteAll(any());
        verify(repository, never()).actualizarDatosSocia(any(), any(), any());
    }

    @Test
    void cambiarElPerfilActualizaElNombreYComunaCopiadosEnLasPrendas() {
        when(repository.actualizarDatosSocia(1L, "Valentina S. Rojas", "Ñuñoa")).thenReturn(3);

        assertEquals(3, service.actualizarDatosSocia(1L, new DatosSociaDTO(" Valentina S. Rojas ", "Ñuñoa "), 1L));
    }

    @Test
    void laBusquedaEscapaLosComodinesDeLike() {
        assertEquals("100!% algodón", ProductoService.escaparLike("100% algodón"));
        assertEquals("eco!_tag", ProductoService.escaparLike("eco_tag"));
        assertEquals("hola!!", ProductoService.escaparLike("hola!"));
        when(repository.buscar(null, "!%")).thenReturn(List.of());

        service.buscar("Todas", " % ");

        verify(repository).buscar(null, "!%");
    }

    @Test
    void laRespuestaIncluyeLaFechaDePublicacion() {
        Producto p = prendaDe(1L);
        p.setCreatedAt(java.time.LocalDateTime.of(2026, 11, 20, 10, 0));
        when(repository.findById(5L)).thenReturn(Optional.of(p));

        assertNotNull(service.obtenerPorId(5L).getCreatedAt());
    }

    private Producto prendaDe(Long partnerId) {
        Producto p = new Producto();
        p.setId(5L);
        p.setPartnerId(partnerId);
        return p;
    }

    @Test
    void buscarSinFiltrosRetornaTodo() {
        when(repository.findAllByOrderByCreatedAtDescIdAsc()).thenReturn(List.of(new Producto(), new Producto()));

        assertEquals(2, service.buscar("Todas", "  ").size());
        verify(repository, never()).buscar(any(), any());
    }

    @Test
    void buscarConFiltros() {
        when(repository.buscar("Bolsos", "lona")).thenReturn(List.of(new Producto()));

        assertEquals(1, service.buscar("Bolsos", " lona ").size());
    }

    @Test
    void obtenerPorIdInexistente() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ProductoNoEncontradoException.class, () -> service.obtenerPorId(99L));
    }
}
