package cpi.playground.runner;

import org.json.simple.JSONValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class CliRunnerTest {
    @Test
    void runsEchoScriptWithSapMessageImport(@TempDir Path temp) throws Exception {
        String text = "Hello CPI";
        Path payload = Files.writeString(temp.resolve("payload.txt"), text);
        Path headers = Files.writeString(temp.resolve("headers.json"), "{\"sample\":\"test\"}");
        Path result = temp.resolve("result.json");

        CliRunner.main(new String[]{
                "--script", Path.of("examples", "echo.groovy").toString(),
                "--body", payload.toString(),
                "--headers", headers.toString(),
                "--output", result.toString()
        });

        Map<?, ?> output = assertInstanceOf(Map.class, JSONValue.parse(Files.readString(result)));
        assertEquals(true, output.get("success"), () -> output.toString());
        assertEquals(text, output.get("body"));
        assertEquals(Map.of("sample", "test"), output.get("headers"));
    }
}
