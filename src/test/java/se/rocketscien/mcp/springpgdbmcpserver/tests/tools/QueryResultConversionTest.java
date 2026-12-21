package se.rocketscien.mcp.springpgdbmcpserver.tests.tools;

import org.junit.jupiter.api.Test;

import se.rocketscien.mcp.springpgdbmcpserver.tests.BaseCallToolTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exotic PostgreSQL types must reach the MCP client as JSON-friendly values,
 * not as JDBC objects (PGobject, PGInterval, PgArray) the MCP layer cannot serialize.
 */
class QueryResultConversionTest extends BaseCallToolTest {

    @Test
    void jsonbIsReturnedAsJsonText() {
        var response = query(ALL_TOKEN, RO_SERVER, "SELECT '{\"a\": 1}'::jsonb AS payload");

        var row = getResponseJson(response).get(0);
        assertThat(row.get("payload").asText()).contains("\"a\"");
    }

    @Test
    void intervalIsReturnedAsText() {
        var response = query(ALL_TOKEN, RO_SERVER, "SELECT interval '1 day 02:03:04' AS duration");

        assertThat(getResponseJson(response).get(0).get("duration").asText()).contains("day");
    }

    @Test
    void arraysAreReturnedAsJsonArrays() {
        var response = query(ALL_TOKEN, RO_SERVER,
                "SELECT ARRAY[1, 2, 3] AS numbers, ARRAY['x', NULL, 'z'] AS texts");

        var row = getResponseJson(response).get(0);
        assertThat(row.get("numbers")).hasSize(3);
        assertThat(row.get("numbers").get(0).asInt()).isEqualTo(1);
        assertThat(row.get("texts")).hasSize(3);
        assertThat(row.get("texts").get(1).isNull()).isTrue();
    }

    @Test
    void byteaIsReturnedAsBase64() {
        var response = query(ALL_TOKEN, RO_SERVER, "SELECT '\\x68656c6c6f'::bytea AS data");

        assertThat(getResponseJson(response).get(0).get("data").asText()).isEqualTo("aGVsbG8=");
    }
}
