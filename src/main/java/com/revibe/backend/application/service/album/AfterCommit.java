package com.revibe.backend.application.service.album;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Ejecuta algo cuando la transacción actual se ha confirmado (sin transacción, al momento). Para lo que no deshace un
 * rollback: si un fichero se borrara antes y luego fallara el commit, la foto seguiría en la BD sin él.
 */
public final class AfterCommit {

    private AfterCommit() {
    }

    public static void run(Runnable action) {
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
