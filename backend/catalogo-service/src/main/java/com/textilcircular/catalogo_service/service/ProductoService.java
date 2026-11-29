package com.textilcircular.catalogo_service.service;

import java.io.IOException;
import java.util.List;
import java.time.ZoneId;
import java.util.Arrays;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.textilcircular.catalogo_service.client.UsuarioClient;
import com.textilcircular.catalogo_service.client.UsuarioDTO;
import com.textilcircular.catalogo_service.dto.DatosSociaDTO;
import com.textilcircular.catalogo_service.dto.ProductoRequestDTO;
import com.textilcircular.catalogo_service.dto.ProductoResponseDTO;
import com.textilcircular.common.error.AccesoDenegadoException;
import com.textilcircular.catalogo_service.exception.CampoInvalidoException;
import com.textilcircular.catalogo_service.exception.ProductoNoEncontradoException;
import com.textilcircular.catalogo_service.model.Categoria;
import com.textilcircular.catalogo_service.model.Producto;
import com.textilcircular.catalogo_service.model.ProductoImagen;
import com.textilcircular.catalogo_service.repository.ProductoImagenRepository;
import com.textilcircular.catalogo_service.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductoService {

    // Valores por defecto que usa la app al publicar (WorkshopViewModel)
    static final double KG_POR_DEFECTO = 0.9;
    static final int LITROS_POR_DEFECTO = 10000;
    static final String DESCRIPCION_POR_DEFECTO = "Prenda confeccionada de manera artesanal y sustentable.";
    static final String ORIGEN_POR_DEFECTO = "Mermas textiles clasificadas en taller";
    static final long COLOR_POR_DEFECTO = 0xFF00A896L;

    private static final String PRENDA_AJENA = "Solo puedes modificar las prendas de tu propio taller";

    private static final byte[] FIRMA_JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };
    private static final byte[] FIRMA_PNG = { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
    private static final byte[] RIFF = { 0x52, 0x49, 0x46, 0x46 }; // "RIFF"
    private static final byte[] WEBP = { 0x57, 0x45, 0x42, 0x50 }; // "WEBP" (bytes 8-11)

    private final ProductoRepository repository;
    private final ProductoImagenRepository imagenRepository;
    private final UsuarioClient usuarioClient;

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> buscar(String categoria, String texto) {
        // "Todas" es el filtro sin categoría del catálogo de la app
        String cat = (categoria == null || categoria.isBlank() || categoria.equals("Todas")) ? null : categoria;
        String q = (texto == null || texto.isBlank()) ? null : escaparLike(texto.trim());
        List<Producto> lista = (cat == null && q == null)
                ? repository.findAllByOrderByCreatedAtDescIdAsc()
                : repository.buscar(cat, q);
        return mapearLista(lista);
    }

    @Transactional(readOnly = true)
    public ProductoResponseDTO obtenerPorId(Long id) {
        return mapearADTO(obtenerEntidad(id));
    }

    @Transactional(readOnly = true)
    public List<ProductoResponseDTO> obtenerPorSocia(Long partnerId) {
        return mapearLista(repository.findByPartnerIdOrderByCreatedAtDescIdAsc(partnerId));
    }

    /**
     * Sin @Transactional a propósito: la consulta HTTP a usuarios-service no debe ocupar una conexión
     * de la base mientras espera. save() abre su propia transacción.
     */
    public ProductoResponseDTO publicar(ProductoRequestDTO dto, Long sociaAutenticada, String authorization) {
        validarCategoria(dto.getCategory());
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, dto.getPartnerId(), "Solo puedes publicar prendas en tu propio taller");
        UsuarioDTO socia = usuarioClient.obtenerSocia(dto.getPartnerId(), authorization);
        Producto p = new Producto();
        aplicarDatos(p, dto, socia);
        return mapearADTO(repository.save(p));
    }

    /** Sin @Transactional por el mismo motivo que publicar(). */
    public ProductoResponseDTO actualizar(Long id, ProductoRequestDTO dto, Long sociaAutenticada, String authorization) {
        validarCategoria(dto.getCategory());
        Producto p = obtenerEntidad(id);
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, p.getPartnerId(), PRENDA_AJENA);
        // Tampoco se puede traspasar la prenda a otra socia
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, dto.getPartnerId(), PRENDA_AJENA);
        UsuarioDTO socia = usuarioClient.obtenerSocia(dto.getPartnerId(), authorization);
        aplicarDatos(p, dto, socia);
        return mapearADTO(repository.save(p));
    }

    @Transactional
    public void eliminar(Long id, Long sociaAutenticada) {
        Producto p = obtenerEntidad(id);
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, p.getPartnerId(), PRENDA_AJENA);
        imagenRepository.deleteById(id); // la foto vive en otra tabla: se borra junto con la prenda
        repository.delete(p);
    }

    /**
     * Elimina todas las prendas (y fotos) de una socia. Lo llama usuarios-service, con el token de la
     * propia socia, antes de eliminar su cuenta: así no quedan prendas huérfanas en el catálogo.
     */
    @Transactional
    public int eliminarDeSocia(Long partnerId, Long sociaAutenticada) {
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, partnerId, "Solo puedes eliminar las prendas de tu propio taller");
        List<Producto> prendas = repository.findByPartnerIdOrderByCreatedAtDescIdAsc(partnerId);
        imagenRepository.deleteAllById(prendas.stream().map(Producto::getId).toList());
        repository.deleteAll(prendas);
        return prendas.size();
    }

    /**
     * Actualiza el nombre y la comuna copiados en las prendas de una socia. Lo llama usuarios-service
     * cuando la socia edita su perfil (el catálogo los copia para listar sin consultar el otro servicio).
     */
    @Transactional
    public int actualizarDatosSocia(Long partnerId, DatosSociaDTO datos, Long sociaAutenticada) {
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, partnerId, "Solo puedes actualizar los datos de tu propio taller");
        return repository.actualizarDatosSocia(partnerId, datos.getName().trim(), datos.getComuna().trim());
    }

    @Transactional
    public ProductoResponseDTO subirImagen(Long id, MultipartFile archivo, Long sociaAutenticada) {
        if (archivo == null || archivo.isEmpty()) {
            throw new CampoInvalidoException("imagen", "Agrega una foto de la prenda con la cámara o la galería");
        }
        Producto p = obtenerEntidad(id);
        AccesoDenegadoException.siNoEsDuena(sociaAutenticada, p.getPartnerId(), PRENDA_AJENA);
        byte[] bytes;
        try {
            bytes = archivo.getBytes();
        } catch (IOException e) {
            throw new CampoInvalidoException("imagen", "No se pudo leer la foto");
        }
        // El tipo se decide por el contenido, no por el Content-Type que declara el cliente (se puede falsear)
        String tipo = tipoDeImagen(bytes);
        if (tipo == null) {
            throw new CampoInvalidoException("imagen", "La foto debe ser una imagen JPG, PNG o WEBP");
        }
        imagenRepository.save(new ProductoImagen(id, bytes));
        p.setImageContentType(tipo);
        p.setImageVersion(System.currentTimeMillis());
        return mapearADTO(repository.save(p));
    }

    /** Bytes y tipo de una foto, para responder GET /api/productos/{id}/imagen. */
    public record Imagen(byte[] datos, String contentType) {
    }

    /** 404 si la prenda no existe o no tiene foto. Solo aquí se leen los bytes de la foto. */
    @Transactional(readOnly = true)
    public Imagen obtenerImagen(Long id) {
        Producto p = obtenerEntidad(id);
        return imagenRepository.findById(id)
                .filter(i -> p.getImageContentType() != null)
                .map(i -> new Imagen(i.getDatos(), p.getImageContentType()))
                .orElseThrow(() -> new ProductoNoEncontradoException("La prenda " + id + " no tiene foto"));
    }

    public List<String> categorias() {
        return Categoria.VALORES;
    }

    /**
     * Tipo real de la imagen según sus primeros bytes ("firma" o magic number), o null si no es
     * JPG, PNG ni WEBP. Así no se guarda (ni se sirve con tipo de imagen) un archivo cualquiera
     * que llegó con Content-Type: image/jpeg.
     */
    public static String tipoDeImagen(byte[] b) {
        if (empiezaCon(b, 0, FIRMA_JPEG)) {
            return "image/jpeg";
        }
        if (empiezaCon(b, 0, FIRMA_PNG)) {
            return "image/png";
        }
        if (empiezaCon(b, 0, RIFF) && empiezaCon(b, 8, WEBP)) {
            return "image/webp";
        }
        return null;
    }

    private static boolean empiezaCon(byte[] datos, int desde, byte[] firma) {
        if (datos.length < desde + firma.length) {
            return false;
        }
        return Arrays.equals(datos, desde, desde + firma.length, firma, 0, firma.length);
    }

    private void validarCategoria(String categoria) {
        if (!Categoria.esValida(categoria)) {
            throw new CampoInvalidoException("category",
                    "Categoría inválida. Valores permitidos: " + String.join(", ", Categoria.VALORES));
        }
    }

    private void aplicarDatos(Producto p, ProductoRequestDTO dto, UsuarioDTO socia) {
        p.setTitle(dto.getTitle().trim());
        p.setPrice(dto.getPrice());
        p.setCategory(dto.getCategory());
        p.setPartnerId(socia.getId());
        p.setPartnerName(socia.getName());
        p.setPartnerComuna(socia.getComuna());
        p.setEcoTag(dto.getEcoTag().trim());
        p.setDescription(textoOPorDefecto(dto.getDescription(), DESCRIPCION_POR_DEFECTO));
        p.setFabricOrigin(textoOPorDefecto(dto.getFabricOrigin(), ORIGEN_POR_DEFECTO));
        p.setKgSaved(dto.getKgSaved() != null ? dto.getKgSaved() : KG_POR_DEFECTO);
        p.setLitersWater(dto.getLitersWater() != null ? dto.getLitersWater() : LITROS_POR_DEFECTO);
        p.setColorHex(dto.getColorHex() != null ? dto.getColorHex() : COLOR_POR_DEFECTO);
    }

    /** La versión cambia con cada foto nueva: misma prenda, URL distinta, así ninguna caché muestra la anterior. */
    private String urlImagen(Producto p) {
        String url = "/api/productos/" + p.getId() + "/imagen";
        return p.getImageVersion() != null ? url + "?v=" + p.getImageVersion() : url;
    }

    private String textoOPorDefecto(String valor, String porDefecto) {
        return (valor == null || valor.isBlank()) ? porDefecto : valor.trim();
    }

    private Producto obtenerEntidad(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ProductoNoEncontradoException("Prenda no encontrada con id: " + id));
    }

    private List<ProductoResponseDTO> mapearLista(List<Producto> lista) {
        return lista.stream().map(this::mapearADTO).toList();
    }

    /**
     * Escapa los comodines de LIKE con "!" (el ESCAPE de ProductoRepository.buscar): buscar "100%"
     * debe encontrar el texto "100%", no "todo lo que empiece con 100".
     */
    public static String escaparLike(String texto) {
        return texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private ProductoResponseDTO mapearADTO(Producto p) {
        ProductoResponseDTO dto = new ProductoResponseDTO();
        dto.setId(p.getId());
        dto.setTitle(p.getTitle());
        dto.setPrice(p.getPrice());
        dto.setCategory(p.getCategory());
        dto.setPartnerId(p.getPartnerId());
        dto.setPartnerName(p.getPartnerName());
        dto.setPartnerComuna(p.getPartnerComuna());
        dto.setEcoTag(p.getEcoTag());
        dto.setKgSaved(p.getKgSaved());
        dto.setLitersWater(p.getLitersWater());
        dto.setDescription(p.getDescription());
        dto.setFabricOrigin(p.getFabricOrigin());
        dto.setColorHex(p.getColorHex());
        // Epoch en ms: la app ordena por fecha real de publicación (antes usaba el id como aproximación)
        dto.setCreatedAt(p.getCreatedAt() != null
                ? p.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : null);
        // imageContentType evita cargar el blob solo para saber si hay foto
        dto.setImageUrl(p.getImageContentType() != null ? urlImagen(p) : null);
        return dto;
    }
}
