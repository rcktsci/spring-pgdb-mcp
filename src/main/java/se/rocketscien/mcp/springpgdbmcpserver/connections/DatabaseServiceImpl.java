package se.rocketscien.mcp.springpgdbmcpserver.connections;

import lombok.RequiredArgsConstructor;
import org.postgresql.util.PGobject;
import org.springframework.stereotype.Service;

import se.rocketscien.mcp.springpgdbmcpserver.config.ServerListConfig;
import se.rocketscien.mcp.springpgdbmcpserver.config.ServerListConfig.ServerConfig;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
class DatabaseServiceImpl implements DatabaseService {

    private final DatabaseConnectionsManager databaseConnectionsManager;
    private final ServerListConfig serverListConfig;
    private final AuthService authService;

    @Override
    public List<Map<String, Object>> listServers() {
        List<Map<String, Object>> result = new ArrayList<>();

        for (var server : serverListConfig.getServers()) {
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("name", server.name());
            info.put("host", server.host());
            info.put("port", server.port());
            info.put("database", server.database());
            info.put("readonly", server.readonly());
            result.add(info);
        }

        return result;
    }

    @Override
    public List<Map<String, Object>> query(String serverName, String sql) throws SQLException {
        var server = findServer(serverName);

        if (!isSelect(sql)) {
            throw new SQLException("Query tool only supports SELECT statements");
        }

        return executeQuery(server, sql);
    }

    @Override
    public Map<String, Object> execute(String serverName, String sql) throws SQLException {
        var server = findServer(serverName);

        if (isReadonly(server)) {
            throw new SQLException("Server '" + serverName + "' is readonly");
        }

        if (isSelect(sql)) {
            var result = executeQuery(server, sql);
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("type", "SELECT");
            response.put("rows", result);
            response.put("rowCount", result.size());
            return response;
        }

        return executeUpdate(server, sql);
    }

    /** The token entry's readonly overrides; when the entry does not specify one, the server's config applies. */
    private boolean isReadonly(ServerConfig server) {
        var tokenValue = authService.tokenReadonly(server.name());
        return tokenValue != null ? tokenValue : server.readonly();
    }

    private List<Map<String, Object>> executeQuery(ServerConfig server, String sql) throws SQLException {
        var readonly = isReadonly(server);

        // Multi-statement batches could COMMIT the read-only transaction and then write.
        if (readonly && !SqlStatementGuard.isSingleStatement(sql)) {
            throw new SQLException("Query tool in read-only mode accepts exactly one SQL statement");
        }

        try (var connection = databaseConnectionsManager.getDataSource(server, readonly).getConnection()) {
            if (readonly) {
                // Re-arm the session default: a previous query may have changed it with set_config().
                try (var statement = connection.createStatement()) {
                    statement.execute("SET default_transaction_read_only = on");
                }
            }

            try (var statement = connection.createStatement();
                 var resultSet = statement.executeQuery(sql)) {
                return readRows(resultSet);
            }
        }
    }

    private static List<Map<String, Object>> readRows(ResultSet resultSet) throws SQLException {
        List<Map<String, Object>> results = new ArrayList<>();
        var metaData = resultSet.getMetaData();
        var columnCount = metaData.getColumnCount();

        while (resultSet.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (var i = 1; i <= columnCount; i++) {
                row.put(metaData.getColumnLabel(i), toJsonValue(resultSet.getObject(i)));
            }
            results.add(row);
        }

        return results;
    }

    /**
     * Converts JDBC values the MCP layer cannot serialize into JSON-friendly ones:
     * PGobject (jsonb, interval, inet, money, ...) becomes its textual value,
     * a SQL array becomes a JSON array.
     */
    private static Object toJsonValue(Object value) throws SQLException {
        return switch (value) {
            case null -> null;
            case PGobject pg -> pg.getValue();
            case Array array -> toList(array);
            default -> value;
        };
    }

    private static List<Object> toList(Array array) throws SQLException {
        Object raw = array.getArray();

        if (raw instanceof Object[] objects) {
            return Arrays.asList(objects);
        }

        int length = java.lang.reflect.Array.getLength(raw);
        List<Object> list = new ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            list.add(java.lang.reflect.Array.get(raw, i));
        }
        return list;
    }

    private Map<String, Object> executeUpdate(ServerConfig server, String sql) throws SQLException {
        Map<String, Object> result = new LinkedHashMap<>();

        try (var conn = databaseConnectionsManager.getDataSource(server, isReadonly(server)).getConnection();
             var stmt = conn.createStatement()) {

            var affectedRows = stmt.executeUpdate(sql);

            result.put("type", sql.trim().split("\\s+")[0]);
            result.put("affectedRows", affectedRows);
        }

        return result;
    }

    private ServerConfig findServer(String name) {
        return serverListConfig.getServers()
                .stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Server not found: " + name));
    }

    private boolean isSelect(String sql) {
        var trimmed = sql.trim().toUpperCase();
        return trimmed.startsWith("SELECT") || trimmed.startsWith("WITH");
    }
}
