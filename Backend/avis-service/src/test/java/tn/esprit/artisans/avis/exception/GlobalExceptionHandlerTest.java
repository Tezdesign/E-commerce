package tn.esprit.artisans.avis.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.DataException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void seulUnVraiDoublonRepond409() {
        var doublon = new ConstraintViolationException("doublon", new SQLException(), "uk_avis_client_produit");
        var tropLong = new DataException("Incorrect string value", new SQLException());

        assertThat(handler.handleIntegrity(new DataIntegrityViolationException("x", doublon)).getStatus()).isEqualTo(409);
        assertThat(handler.handleIntegrity(new DataIntegrityViolationException("x", tropLong)).getStatus()).isEqualTo(500);
    }
}
