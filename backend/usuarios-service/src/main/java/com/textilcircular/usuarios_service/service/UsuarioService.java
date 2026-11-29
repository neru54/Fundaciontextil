package com.textilcircular.usuarios_service.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.textilcircular.usuarios_service.dto.ActualizarUsuarioRequestDTO;
import com.textilcircular.usuarios_service.dto.LoginRequestDTO;
import com.textilcircular.usuarios_service.dto.RegistroRequestDTO;
import com.textilcircular.usuarios_service.dto.UsuarioResponseDTO;
import com.textilcircular.usuarios_service.exception.CredencialesInvalidasException;
import com.textilcircular.usuarios_service.exception.DatoDuplicadoException;
import com.textilcircular.usuarios_service.exception.UsuarioNoEncontradoException;
import com.textilcircular.usuarios_service.model.Usuario;
import com.textilcircular.usuarios_service.repository.UsuarioRepository;
import com.textilcircular.usuarios_service.validation.RutUtils;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UsuarioResponseDTO registrar(RegistroRequestDTO dto) {
        String email = normalizarEmail(dto.getEmail());
        String rut = RutUtils.normalizar(dto.getRut());
        if (repository.existsByEmail(email)) {
            throw new DatoDuplicadoException("email", "Ya existe una socia registrada con ese correo");
        }
        if (repository.existsByRut(rut)) {
            throw new DatoDuplicadoException("rut", "Ya existe una socia registrada con ese RUT");
        }
        Usuario u = new Usuario();
        u.setName(dto.getName().trim());
        u.setRut(rut);
        u.setEmail(email);
        u.setPhone(normalizarTelefono(dto.getPhone()));
        u.setComuna(dto.getComuna().trim());
        u.setWorkshopName(dto.getWorkshopName().trim());
        u.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        try {
            // saveAndFlush: si dos registros iguales llegan a la vez, el UNIQUE de la base
            // falla aquí (dentro del try) y se responde 409 en vez de 500
            return mapearADTO(repository.saveAndFlush(u));
        } catch (DataIntegrityViolationException e) {
            throw new DatoDuplicadoException("email", "Ya existe una socia registrada con ese correo o RUT");
        }
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO login(LoginRequestDTO dto) {
        // Mismo mensaje si no existe el correo o la contraseña es incorrecta
        Usuario u = repository.findByEmail(normalizarEmail(dto.getEmail()))
                .filter(encontrado -> passwordEncoder.matches(dto.getPassword(), encontrado.getPasswordHash()))
                .orElseThrow(() -> new CredencialesInvalidasException("Correo o contraseña incorrectos"));
        return mapearADTO(u);
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO obtenerPorId(Long id) {
        return mapearADTO(obtenerEntidad(id));
    }

    @Transactional
    public UsuarioResponseDTO actualizar(Long id, ActualizarUsuarioRequestDTO dto) {
        Usuario u = obtenerEntidad(id);
        String email = normalizarEmail(dto.getEmail());
        if (repository.existsByEmailAndIdNot(email, id)) {
            throw new DatoDuplicadoException("email", "Ya existe una socia registrada con ese correo");
        }
        u.setName(dto.getName().trim());
        u.setEmail(email);
        u.setPhone(normalizarTelefono(dto.getPhone()));
        u.setComuna(dto.getComuna().trim());
        u.setWorkshopName(dto.getWorkshopName().trim());
        return mapearADTO(repository.save(u));
    }

    @Transactional
    public void eliminar(Long id) {
        repository.delete(obtenerEntidad(id));
    }

    private Usuario obtenerEntidad(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new UsuarioNoEncontradoException("Socia no encontrada con id: " + id));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizarTelefono(String phone) {
        return phone.replace(" ", "").replace("-", "");
    }

    private UsuarioResponseDTO mapearADTO(Usuario u) {
        UsuarioResponseDTO dto = new UsuarioResponseDTO();
        dto.setId(u.getId());
        dto.setName(u.getName());
        dto.setRut(u.getRut());
        dto.setEmail(u.getEmail());
        dto.setPhone(u.getPhone());
        dto.setComuna(u.getComuna());
        dto.setWorkshopName(u.getWorkshopName());
        dto.setMemberCode(String.format("TC-%03d", u.getId()));
        return dto;
    }
}
