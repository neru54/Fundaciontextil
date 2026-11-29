package com.textilcircular.catalogo_service;

import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.textilcircular.common.arranque.AplicacionTextil;

@SpringBootApplication
public class CatalogoServiceApplication {

    public static void main(String[] args) {
        AplicacionTextil.iniciar(CatalogoServiceApplication.class, args);
    }
}
