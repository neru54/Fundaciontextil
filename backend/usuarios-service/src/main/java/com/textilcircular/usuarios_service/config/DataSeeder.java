package com.textilcircular.usuarios_service.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.textilcircular.usuarios_service.model.Usuario;
import com.textilcircular.usuarios_service.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Socias de ejemplo (las mismas de SampleData en la app). Solo se cargan con la tabla vacía.
 * Los ids 1, 2 y 3 son los que usa catalogo-service en sus prendas de ejemplo.
 * Activo por defecto en desarrollo; en el perfil "prod" se apaga salvo SEED_DEMO_DATA=true,
 * porque crea cuentas con contraseñas conocidas.
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        crear("Valentina Silva", "11111111-1", "valentina@textilcircular.cl", "+56912345678",
                "Conchalí", "Taller Manos del Telar", "telar2026");
        crear("Carmen Morales", "22222222-2", "carmen@textilcircular.cl", "+56922223333",
                "Paine", "Taller Hilos de Paine", "lana2026");
        crear("Camila Henríquez", "33333333-3", "camila@textilcircular.cl", "+56933334444",
                "Recoleta", "Taller Ripstop Urbano", "nylon2026");
        log.info("Socias de ejemplo cargadas. Cuenta demo: valentina@textilcircular.cl / telar2026");
    }

    private void crear(String name, String rut, String email, String phone,
            String comuna, String workshopName, String password) {
        Usuario u = new Usuario();
        u.setName(name);
        u.setRut(rut);
        u.setEmail(email);
        u.setPhone(phone);
        u.setComuna(comuna);
        u.setWorkshopName(workshopName);
        u.setPasswordHash(passwordEncoder.encode(password));
        repository.save(u);
    }
}
