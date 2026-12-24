package dev.resilientshop.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Chapter 14: a slow remote call inside a transaction starves the pool. */
@SpringBootTest(properties = {
        "spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.connection-timeout=300"})
@Import(Containers.class)
class ConnectionHoldingTests {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    PlatformTransactionManager transactions;

    @Autowired
    DataSource dataSource;

    private static void slowRemoteCall() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private long failures(Runnable work) {
        List<Future<?>> results = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 6; i++) {
                results.add(executor.submit(work));
            }
        }
        return results.stream().filter(f -> f.state() == Future.State.FAILED).count();
    }

    @Test
    void callingOutsideInsideATransactionRunsOutOfConnections() {
        var tx = new TransactionTemplate(transactions);

        long failed = failures(() -> tx.executeWithoutResult(status -> {
            jdbc.sql("select 1").query(Integer.class).single();
            slowRemoteCall(); // the connection is still held here
        }));

        assertThat(failed).isGreaterThan(0);
    }

    @Test
    void callingOutsideTheTransactionDoesNot() {
        var tx = new TransactionTemplate(transactions);

        long failed = failures(() -> {
            tx.executeWithoutResult(status ->
                    jdbc.sql("select 1").query(Integer.class).single());
            slowRemoteCall(); // no connection held
        });

        assertThat(failed).isZero();
    }
}
