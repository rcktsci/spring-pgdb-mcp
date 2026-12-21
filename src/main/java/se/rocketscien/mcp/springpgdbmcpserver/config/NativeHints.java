package se.rocketscien.mcp.springpgdbmcpserver.config;

import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * GraalVM hints for JDK types the MCP error path serializes at runtime.
 *
 * <p>Without them an error carrying an exception fails inside the native image with
 * {@code MissingReflectionRegistrationError} (e.g. while Jackson serializes the stack trace),
 * and the original cause is never shown.
 */
public class NativeHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
        hints.reflection().registerType(
                StackTraceElement.class,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.ACCESS_PUBLIC_FIELDS);
    }
}
