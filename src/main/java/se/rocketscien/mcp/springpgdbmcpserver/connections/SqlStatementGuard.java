package se.rocketscien.mcp.springpgdbmcpserver.connections;

/**
 * Tells whether a SQL string contains exactly one statement.
 *
 * <p>Statement boundaries are found with the same lexical rules PostgreSQL uses for strings,
 * quoted identifiers, comments and dollar quoting. When the guard is in doubt it returns
 * {@code false}: rejecting a valid query is cheap, while accepting a two-statement string
 * would defeat it.
 */
final class SqlStatementGuard {

    private SqlStatementGuard() {
    }

    static boolean isSingleStatement(String sql) {
        int statements = 0;
        boolean content = false;
        int i = 0;

        while (i < sql.length()) {
            char c = sql.charAt(i);

            if (c == '-' && isAt(sql, i + 1, '-')) {
                i = skipLineComment(sql, i + 2);
            } else if (c == '/' && isAt(sql, i + 1, '*')) {
                i = skipBlockComment(sql, i);
                if (i < 0) {
                    return false;
                }
            } else if (c == '\'') {
                i = skipQuoted(sql, i, isEscapeString(sql, i), '\'');
                if (i < 0) {
                    return false;
                }
                content = true;
            } else if (c == '"') {
                i = skipQuoted(sql, i, false, '"');
                if (i < 0) {
                    return false;
                }
                content = true;
            } else if (c == '$' && !isIdentifierPart(sql, i - 1)) {
                int tagEnd = dollarTagEnd(sql, i);
                if (tagEnd < 0) {
                    i++;
                    continue;
                }
                String delimiter = sql.substring(i, tagEnd + 1);
                int close = sql.indexOf(delimiter, tagEnd + 1);
                if (close < 0) {
                    return false;
                }
                i = close + delimiter.length();
                content = true;
            } else if (c == ';') {
                if (content) {
                    statements++;
                }
                content = false;
                i++;
            } else {
                if (!Character.isWhitespace(c)) {
                    content = true;
                }
                i++;
            }
        }

        if (content) {
            statements++;
        }
        return statements == 1;
    }

    private static int skipLineComment(String sql, int start) {
        int end = sql.indexOf('\n', start);
        return end < 0 ? sql.length() : end;
    }

    private static int skipBlockComment(String sql, int start) {
        int depth = 1;
        int i = start + 2;

        while (i < sql.length()) {
            if (sql.charAt(i) == '/' && isAt(sql, i + 1, '*')) {
                depth++;
                i += 2;
            } else if (sql.charAt(i) == '*' && isAt(sql, i + 1, '/')) {
                depth--;
                i += 2;
                if (depth == 0) {
                    return i;
                }
            } else {
                i++;
            }
        }
        return -1;
    }

    /** Skips a quoted literal or identifier; doubled quotes are escapes, backslashes only in E strings. */
    private static int skipQuoted(String sql, int start, boolean backslashEscapes, char quote) {
        int i = start + 1;

        while (i < sql.length()) {
            char c = sql.charAt(i);

            if (backslashEscapes && c == '\\') {
                i += 2;
            } else if (c == quote) {
                if (isAt(sql, i + 1, quote)) {
                    i += 2;
                } else {
                    return i + 1;
                }
            } else {
                i++;
            }
        }
        return -1;
    }

    /** True for E'...' (but not for an identifier ending in E, such as {@code xE'...'}). */
    private static boolean isEscapeString(String sql, int quoteIndex) {
        if (quoteIndex == 0) {
            return false;
        }
        char prefix = sql.charAt(quoteIndex - 1);
        if (prefix != 'E' && prefix != 'e') {
            return false;
        }
        return quoteIndex == 1 || !isIdentifierPart(sql, quoteIndex - 2);
    }

    /** Index of the closing '$' of a {@code $tag$} opener, or -1 when this '$' starts no tag. */
    private static int dollarTagEnd(String sql, int start) {
        int i = start + 1;

        if (i < sql.length() && sql.charAt(i) == '$') {
            return i;
        }
        if (i >= sql.length() || !isTagStart(sql.charAt(i))) {
            return -1;
        }
        i++;
        while (i < sql.length() && isTagPart(sql.charAt(i))) {
            i++;
        }
        return i < sql.length() && sql.charAt(i) == '$' ? i : -1;
    }

    private static boolean isTagStart(char c) {
        return Character.isLetter(c) || c == '_';
    }

    private static boolean isTagPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    /**
     * Whether the character can belong to an identifier. All non-ASCII characters count,
     * because PostgreSQL accepts any of them in identifiers; being generous here can only
     * make the guard reject more, never less.
     */
    private static boolean isIdentifierPart(String sql, int index) {
        if (index < 0) {
            return false;
        }
        char c = sql.charAt(index);
        return c >= 0x80 || Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }

    private static boolean isAt(String sql, int index, char expected) {
        return index < sql.length() && sql.charAt(index) == expected;
    }
}
