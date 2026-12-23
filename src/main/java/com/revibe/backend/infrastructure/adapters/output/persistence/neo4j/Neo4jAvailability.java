package com.revibe.backend.infrastructure.adapters.output.persistence.neo4j;

import com.revibe.backend.application.ports.output.outbox.GraphUnavailableException;
import java.util.function.Supplier;
import org.neo4j.driver.exceptions.ServiceUnavailableException;
import org.neo4j.driver.exceptions.SessionExpiredException;
import org.neo4j.driver.exceptions.TransientException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;

/** Distingue "Neo4j no está disponible" (se puede reintentar o seguir sin él) de un error de verdad. */
final class Neo4jAvailability {

    private Neo4jAvailability() {
    }

    /** Ejecuta una operación en Neo4j traduciendo los fallos de disponibilidad. */
    static <T> T call(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (RuntimeException e) {
            if (isUnavailable(e)) {
                throw new GraphUnavailableException("Neo4j no disponible: " + e.getMessage(), e);
            }
            throw e;
        }
    }

    /**
     * Neo4jClient a veces devuelve la excepción del driver y a veces la traduce a una DataAccessException de Spring: se
     * revisa toda la cadena de causas.
     */
    private static boolean isUnavailable(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ServiceUnavailableException
                    || t instanceof SessionExpiredException
                    || t instanceof TransientException
                    || t instanceof TransientDataAccessException
                    || t instanceof RecoverableDataAccessException
                    || t instanceof DataAccessResourceFailureException) {
                return true;
            }
        }
        return false;
    }
}
