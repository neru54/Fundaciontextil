package com.textilcircular.catalogo_service.client;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.textilcircular.common.error.ServicioNoDisponibleException;
import com.textilcircular.catalogo_service.exception.SociaNoEncontradaException;

/** Comunicación con usuarios-service por HTTP. */
@Component
public class UsuarioClient {

    private static final String NO_DISPONIBLE = "usuarios-service no está disponible, intenta más tarde";

    private final RestClient restClient;

    public UsuarioClient(@Value("${usuarios-service.url}") String baseUrl,
            @Value("${usuarios-service.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${usuarios-service.read-timeout-ms:3000}") int readTimeoutMs) {
        // Sin timeouts, si usuarios-service se cuelga (en AWS: no responde en vez de rechazar),
        // cada publicación dejaría un hilo esperando indefinidamente
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /**
     * Datos de la socia. Se reenvía el token de la propia socia: usuarios-service solo
     * entrega el perfil a su dueña, y quien publica es justamente esa socia.
     */
    public UsuarioDTO obtenerSocia(Long id, String authorization) {
        try {
            return restClient.get()
                    .uri("/api/usuarios/{id}", id)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(UsuarioDTO.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) {
                throw new SociaNoEncontradaException("No existe una socia con id: " + id);
            }
            throw e;
        } catch (HttpServerErrorException | ResourceAccessException e) {
            // 5xx de usuarios-service, conexión rechazada o timeout
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
    }
}
