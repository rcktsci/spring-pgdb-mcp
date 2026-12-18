package se.rocketscien.mcp.springpgdbmcpserver.connections;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SqlStatementGuardTest {

    @Test
    void acceptsSingleStatement() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 1")).isTrue();
    }

    @Test
    void acceptsSingleStatementWithTrailingSemicolon() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 1;")).isTrue();
    }

    @Test
    void acceptsSingleStatementWithTrailingComment() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 1; -- done")).isTrue();
    }

    @Test
    void acceptsEmptyStatementsAroundTheOnlyStatement() {
        assertThat(SqlStatementGuard.isSingleStatement("; SELECT 1;;")).isTrue();
    }

    @Test
    void rejectsTwoStatements() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 1; DELETE FROM t")).isFalse();
    }

    @Test
    void rejectsSetConfigFollowedByCommitAndDelete() {
        assertThat(SqlStatementGuard.isSingleStatement(
                "SELECT set_config('default_transaction_read_only','off',false); COMMIT; DELETE FROM t"))
                .isFalse();
    }

    @Test
    void ignoresSemicolonInSingleQuotedString() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 'a;b'")).isTrue();
    }

    @Test
    void ignoresSemicolonAfterDoubledQuote() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 'it''s; fine'")).isTrue();
    }

    @Test
    void handlesEscapeStringQuotes() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT E'a\\'; DELETE FROM t'")).isTrue();
    }

    @Test
    void treatsBackslashAsOrdinaryInStandardString() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 'a\\'; DELETE FROM t")).isFalse();
    }

    @Test
    void ignoresSemicolonInQuotedIdentifier() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT \"a;b\" FROM t")).isTrue();
    }

    @Test
    void handlesDoubledQuoteInIdentifier() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT \"a\"\"b;c\" FROM t")).isTrue();
    }

    @Test
    void ignoresSemicolonInLineComment() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 1 -- ; DELETE FROM t\n")).isTrue();
    }

    @Test
    void ignoresSemicolonInBlockComment() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT /* ; DELETE FROM t */ 1")).isTrue();
    }

    @Test
    void handlesNestedBlockComments() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT /* /* ; */ ; */ 1")).isTrue();
    }

    @Test
    void ignoresSemicolonInDollarQuotedString() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT $q$; DELETE FROM t; $q$")).isTrue();
    }

    @Test
    void dollarQuoteAfterIdentifierIsNotAString() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT x$q$; SELECT $q$foo$q$")).isFalse();
    }

    @Test
    void rejectsUnterminatedDollarQuote() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT $q$; DELETE FROM t")).isFalse();
    }

    @Test
    void rejectsUnterminatedString() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 'a; DELETE FROM t")).isFalse();
    }

    @Test
    void rejectsUnterminatedBlockComment() {
        assertThat(SqlStatementGuard.isSingleStatement("SELECT 1 /* ; DELETE FROM t")).isFalse();
    }
}
