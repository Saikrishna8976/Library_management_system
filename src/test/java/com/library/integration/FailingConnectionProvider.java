
package com.library.integration;

import com.library.config.DatabaseConnection;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import java.util.Locale;
import java.util.Objects;

/**
 * Injects deterministic failures into test transactions.
 */
final class FailingConnectionProvider extends DatabaseConnection {

    /**
     * Defines supported transaction failure points.
     */
    enum FailurePoint {
        BEFORE_INVENTORY_UPDATE,
        BEFORE_COMMIT
    }

    private final DatabaseConnection delegate;
    private final FailurePoint failurePoint;

    /**
     * Initializes the failure-injecting connection provider.
     *
     * @param delegate the actual test connection provider
     * @param failurePoint the required failure point
     */
    FailingConnectionProvider(
            DatabaseConnection delegate,
            FailurePoint failurePoint) {

        super(
                System.getenv("TEST_DB_URL"),
                System.getenv("TEST_DB_USER"),
                System.getenv("TEST_DB_PASSWORD"));

        this.delegate = Objects.requireNonNull(delegate);
        this.failurePoint = Objects.requireNonNull(failurePoint);
    }

    /**
     * Returns a connection that injects transaction failures.
     *
     * @return the wrapped database connection
     * @throws SQLException if connection fails
     */
    @Override
    public Connection getConnection() throws SQLException {

        Connection connection = delegate.getConnection();

        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {

                    if ("commit".equals(method.getName())
                            && failurePoint
                            == FailurePoint.BEFORE_COMMIT) {

                        throw createFailure();
                    }

                    if ("prepareStatement".equals(method.getName())
                            && args != null
                            && args.length > 0
                            && args[0] instanceof String sql) {

                        PreparedStatement statement =
                                (PreparedStatement) invoke(
                                        connection, method, args);

                        return wrapStatement(statement, sql);
                    }

                    return invoke(connection, method, args);
                });
    }

    /**
     * Wraps a statement to inject inventory update failures.
     *
     * @param statement the actual prepared statement
     * @param sql the SQL statement
     * @return the wrapped prepared statement
     */
    private PreparedStatement wrapStatement(
            PreparedStatement statement, String sql) {

        String normalizedSql = sql
                .strip()
                .replaceAll("\\s+", " ")
                .toUpperCase(Locale.ROOT);

        boolean inventoryUpdate =
                normalizedSql.startsWith("UPDATE BOOK ")
                && normalizedSql.contains("AVAILABLE_COPIES");

        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                (proxy, method, args) -> {

                    boolean execution =
                            "executeUpdate".equals(method.getName())
                            || "executeQuery".equals(method.getName())
                            || "execute".equals(method.getName())
                            || "executeLargeUpdate".equals(
                                    method.getName());

                    if (execution
                            && inventoryUpdate
                            && failurePoint
                            == FailurePoint.BEFORE_INVENTORY_UPDATE) {

                        throw createFailure();
                    }

                    return invoke(statement, method, args);
                });
    }

    /**
     * Invokes a method while preserving its original exception.
     *
     * @param target the underlying JDBC object
     * @param method the invoked method
     * @param args the method arguments
     * @return the method result
     * @throws Throwable if invocation fails
     */
    private Object invoke(
            Object target, Method method, Object[] args)
            throws Throwable {

        try {
            return method.invoke(target, args);

        } catch (InvocationTargetException exception) {

            throw exception.getCause();
        }
    }

    /**
     * Creates a deterministic test exception.
     *
     * @return the injected SQL exception
     */
    private SQLException createFailure() {

        return new SQLException(
                "Injected transaction failure",
                "XX999");
    }
}
