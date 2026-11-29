package com.textilcircular.catalogo_service.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ClassPathResource;

import com.textilcircular.catalogo_service.model.Producto;
import com.textilcircular.catalogo_service.model.ProductoImagen;
import com.textilcircular.catalogo_service.repository.ProductoImagenRepository;
import com.textilcircular.catalogo_service.repository.ProductoRepository;

@ExtendWith(MockitoExtension.class)
class DataSeederTest {

    @Mock
    private ProductoRepository repository;

    @Mock
    private ProductoImagenRepository imagenRepository;

    @InjectMocks
    private DataSeeder seeder;

    @Test
    void lasSeisFotosDeEjemploEstanEnElJarYSonJpeg() throws Exception {
        for (DataSeeder.Ejemplo e : DataSeeder.EJEMPLOS) {
            ClassPathResource foto = new ClassPathResource(DataSeeder.CARPETA_FOTOS + e.foto());
            assertTrue(foto.exists(), "falta " + e.foto());
            byte[] inicio = foto.getInputStream().readNBytes(3);
            assertEquals((byte) 0xFF, inicio[0], e.foto() + " no es JPEG");
            assertEquals((byte) 0xD8, inicio[1], e.foto() + " no es JPEG");
        }
    }

    @Test
    void conLaTablaVaciaCreaLasPrendasYGuardaCadaFotoEnSuTabla() {
        when(repository.count()).thenReturn(0L);
        long[] siguienteId = { 1 };
        List<Producto> guardadas = new ArrayList<>();
        when(repository.save(any(Producto.class))).thenAnswer(inv -> {
            Producto p = inv.getArgument(0);
            p.setId(siguienteId[0]++);
            guardadas.add(p);
            return p;
        });
        ArgumentCaptor<ProductoImagen> fotos = ArgumentCaptor.forClass(ProductoImagen.class);

        seeder.run();

        assertEquals(6, guardadas.size());
        verify(imagenRepository, times(6)).save(fotos.capture());
        for (Producto p : guardadas) {
            assertEquals("image/jpeg", p.getImageContentType(), p.getTitle() + " sin foto");
            assertNotNull(p.getImageVersion());
        }
        // Cada foto queda asociada al id de su prenda
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L, 6L), fotos.getAllValues().stream().map(ProductoImagen::getProductoId).toList());
        assertTrue(fotos.getAllValues().stream().allMatch(f -> f.getDatos().length > 10_000));
    }

    @Test
    void conPrendasYaCargadasNoHaceNada() {
        when(repository.count()).thenReturn(6L);

        seeder.run();

        verify(repository, never()).save(any());
        verify(imagenRepository, never()).save(any());
    }
}
