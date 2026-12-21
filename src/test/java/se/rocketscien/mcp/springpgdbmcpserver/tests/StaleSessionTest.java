package se.rocketscien.mcp.springpgdbmcpserver.tests;

import org.junit.jupiter.api.Test;

import se.rocketscien.mcp.springpgdbmcpserver.tests.BaseCallToolTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A client that held a session before the server restarted keeps sending its old
 * mcp-session-id. The transport must answer 404 (the MCP spec's signal to re-initialize),
 * never 500 - a 500 leaves the client stuck on a dead session forever.
 */
class StaleSessionTest extends BaseCallToolTest {

    @Test
    void unknownSessionIsNotFound() throws Exception {
        var response = post(ALL_TOKEN, """
                {"jsonrpc": "2.0", "id": 1, "method": "tools/list", "params": {}}
                """, "dead-session-id");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("Session not found");
    }
}
