package com.revibe.backend.application.service.album;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Ejecuta algo cuando la transacción actual se ha confirmado (sin transacción, al momento). Para borrar ficheros del
 * almacén: si se borraran antes y luego fallara el commit, la foto seguiría en la BD sin fichero.
 */
final class AfterCommit {

    private AfterCommit() {
    }

    static void run(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
