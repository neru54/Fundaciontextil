package com.textilcircular.common.arranque;

import java.time.ZoneId;
import java.util.TimeZone;

import org.springframework.boot.SpringApplication;

/** Arranque común de los microservicios. */
public final class AplicacionTextil {

    private AplicacionTextil() {
    }

    /**
     * Fija la zona horaria antes de arrancar: las fechas (createdAt) usan la de la JVM, y en AWS la
     * instancia corre en UTC. Configurable con APP_TIMEZONE.
     */
    public static void iniciar(Class<?> aplicacion, String[] args) {
        String zona = System.getenv().getOrDefault("APP_TIMEZONE", "America/Santiago");
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of(zona)));
        SpringApplication.run(aplicacion, args);
    }
}
