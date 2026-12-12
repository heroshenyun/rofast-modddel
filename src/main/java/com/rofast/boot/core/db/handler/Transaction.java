package com.rofast.boot.core.db.handler;

import com.rofast.boot.tools.SpringUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.springframework.transaction.support.TransactionCallback;


@Log4j2
public class Transaction {

    private static volatile TransactionTemplate transactionTemplate;
    private static final AtomicLong TX_COUNTER = new AtomicLong(0);

    private static TransactionTemplate getTemplate() {
        if (transactionTemplate == null) {
            synchronized (Transaction.class) {
                if (transactionTemplate == null) {
                    var jdbcTemplate = SpringUtils.getBean(JdbcTemplate.class);
                    var dataSource = jdbcTemplate.getDataSource();
                    PlatformTransactionManager manager = new DataSourceTransactionManager(dataSource);
                    DefaultTransactionDefinition definition = new DefaultTransactionDefinition();
                    definition.setTimeout(30);
                    transactionTemplate = new TransactionTemplate(manager, definition);
                }
            }
        }
        return transactionTemplate;
    }

    public static void execute(Consumer<TransactionStatus> consumer) {
        long txId = TX_COUNTER.incrementAndGet();
        getTemplate().executeWithoutResult(status -> {
            try {
                log.info("========开启事务[tx#{}]==========", txId);
                consumer.accept(status);
                log.info("========事务提交[tx#{}]==========", txId);
            } catch (Exception e) {
                log.info("========事务回滚[tx#{}], 原因:{}==========", txId, e.getMessage());
                throw e;
            }
        });
    }

    public static <T> T execute(TransactionCallback<T> callback) {
        long txId = TX_COUNTER.incrementAndGet();
        log.info("========开启事务[tx#{}]==========", txId);
        return getTemplate().execute(status -> {
            try {
                T result = callback.doInTransaction(status);
                log.info("========事务提交[tx#{}]==========", txId);
                return result;
            } catch (Exception e) {
                log.info("========事务回滚[tx#{}], 原因:{}==========", txId, e.getMessage());
                throw e;
            }
        });
    }

}
