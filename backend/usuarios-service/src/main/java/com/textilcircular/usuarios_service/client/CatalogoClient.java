package com.textilcircular.usuarios_service.client;

import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.textilcircular.common.error.ServicioNoDisponibleException;

/**
 * Comunicación con catalogo-service. El catálogo copia el nombre y la comuna de la socia en cada prenda,
 * así que usuarios-service le avisa cuando esos datos cambian o la cuenta se elimina.
 * Se reenvía el token de la propia socia: el catálogo solo acepta cambios sobre las prendas de quien firma.
 */
@Component
public class CatalogoClient {

    private static final String NO_DISPONIBLE = "El catálogo no está disponible en este momento, intenta más tarde";

    private final RestClient restClient;

    public CatalogoClient(@Value("${catalogo-service.url}") String baseUrl,
            @Value("${catalogo-service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${catalogo-service.read-timeout-ms:5000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** Elimina todas las prendas de la socia. 503 si el catálogo no responde o falla. */
    public void eliminarPrendasDe(Long sociaId, String authorization) {
        try {
            restClient.delete()
                    .uri("/api/productos/socia/{id}", sociaId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
    }

    /** Actualiza nombre y comuna en las prendas de la socia. Lanza RestClientException si falla. */
    public void actualizarDatosSocia(Long sociaId, String nombre, String comuna, String authorization) {
        restClient.put()
                .uri("/api/productos/socia/{id}/datos", sociaId)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .body(Map.of("name", nombre, "comuna", comuna))
                .retrieve()
                .toBodilessEntity();
    }
}
