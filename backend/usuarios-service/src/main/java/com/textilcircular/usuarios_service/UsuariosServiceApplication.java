package com.textilcircular.usuarios_service;

import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.textilcircular.common.arranque.AplicacionTextil;

@SpringBootApplication
public class UsuariosServiceApplication {

    public static void main(String[] args) {
        AplicacionTextil.iniciar(UsuariosServiceApplication.class, args);
    }
}
