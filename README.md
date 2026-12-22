# Integration Groovy Runner

Unofficial local runner for SAP Integration Suite (Cloud Integration/CPI) Groovy `processData(Message)` scripts, without an SAP tenant or runtime. The runner supplies an in-memory message, exchange, and message log. It also supports local XSLT transformations through Saxon-HE.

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

The CLI accepts optional `--headers` and `--properties` JSON files. Use `--mode xslt` to run a stylesheet. The runner is not a sandbox; run only scripts you trust.

## Playground integration

`target\groovy-runner.jar` is also the classpath dependency for the playground's separate `runner\CpiRunner.java`. To test a local upgrade, use the built JAR as `runner\groovy-runner.jar` in that checkout and rebuild the playground. Its `CpiRunner.java` entry point and JSON protocol do not change.

## Compatibility and licensing

This is an unofficial project, not affiliated with or supported by SAP. The source under SAP package names is local compatibility code so existing imports resolve. It is not the SAP SDK, does not call real JCo destinations, and does not reproduce the behavior of tenant services. Do not copy SAP runtime JARs, JCo binaries, or SAP implementation code into this project.

Project source is licensed under [Apache-2.0](LICENSE). Maven dependencies retain their own licenses. The public repository is source-only; build the fat JAR locally. Review dependency redistribution terms, required notices, and any source-availability obligations before publishing a binary or container that includes it.
