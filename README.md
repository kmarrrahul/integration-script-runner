# Integration Script Runner

Unofficial local Groovy/XSLT script runner for SAP Integration Suite (Cloud Integration/CPI), without an SAP tenant or runtime. Runs Groovy `processData(Message)` scripts with an in-memory message, exchange, and message log, Message Mapping Groovy UDFs (`Output` and `MappingContext`), and XSLT transformations through Saxon-HE.

## Build and run

Requires JDK 17 and Maven. Build and test the self-contained JAR:

```powershell
mvn clean verify
```

Run the included [echo script](examples/echo.groovy), which imports the SAP `Message` API and returns the input unchanged:

```powershell
Set-Content -NoNewline -Encoding ascii target\payload.txt 'Hello CPI'
java -jar target\groovy-runner.jar --script examples\echo.groovy --body target\payload.txt --output target\result.json
Get-Content target\result.json
```

The CLI accepts optional `--headers` and `--properties` JSON files. Use `--mode xslt` to run a stylesheet, or `--mode udf` to run a Message Mapping Groovy UDF (with optional `--function <name>` and `--args <json-array-path>`; `--body` is not required):

```powershell
java -jar target\groovy-runner.jar --mode udf --script path\to\udf.groovy --function myFunc --args target\args.json --output target\result.json
```

In `--mode udf`:
- Single-value UDFs return the value in `body`.
- Single-`Output` UDFs return queue entries in `values` (and JSON array string in `body`).
- Multi-`Output` UDFs (in any parameter position) return a keyed map in `outputs` (and JSON object string in `body`).
- `Output` uses compatibility marker constants `"SUPPRESS"`, `"CONTEXT_CHANGE"`, and `"XSI_NIL"` (no proprietary internal tokens).
- `MappingContext` implements `ExchangePropertyProvider` and backs `getHeader`/`setHeader`/`getProperty`/`setProperty` with mutable maps.
- Bare package imports (e.g., `import java.math`) are preprocessed automatically via `UdfSupport.preprocessScript(...)` for both CLI and `CpiRunner` calls, overloaded methods are scored by array-vs-scalar compatibility, and primitive/boxed/array/scalar coercions cover `String`, `int`, `short`, `byte`, `long`, `float`, `double`, `boolean`, `BigDecimal`, and `Object[]`.

The runner is not a sandbox; run only scripts you trust.

## Playground integration

`target\groovy-runner.jar` is also the classpath dependency for the playground's separate `runner\CpiRunner.java`. To test a local upgrade, use the built JAR as `runner\groovy-runner.jar` in that checkout and rebuild the playground. Its `CpiRunner.java` entry point and JSON protocol do not change.

## Compatibility and licensing

This is an unofficial project, not affiliated with or supported by SAP. The source under SAP package names is local compatibility code so existing imports resolve. It is not the SAP SDK, does not call real JCo destinations, and does not reproduce the behavior of tenant services. Do not copy SAP runtime JARs, JCo binaries, or SAP implementation code into this project.

Project source is licensed under [Apache-2.0](LICENSE). Maven dependencies retain their own licenses. The public repository is source-only; build the fat JAR locally. Review dependency redistribution terms, required notices, and any source-availability obligations before publishing a binary or container that includes it.
