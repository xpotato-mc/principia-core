# Material Lib の固定版

[Material Lib 0.2.0-dev.2](https://github.com/xpotato-mc/material-lib/releases/tag/v0.2.0-dev.2) の各ローダー用 JAR をそのまま使用します。Core のビルド時に SHA-256 を確認します。Core JAR には取り込まず、開発実行とローカル Maven にも同じ JAR を渡します。

更新時は Material Lib 側で `./gradlew clean build publish` と `python3 tools/check_mods.py` を実行し、両版を専用リポジトリで公開し、gradle.properties の lib_version、fabric_lib_sha256 と lib_sha256 を更新します。Core 側で契約試験、外部利用試験、GameTest と `python3 tools/check_jar.py neoforge/build/libs/*.jar fabric/build/libs/*.jar` を実行してください。

## Weather の固定版

[Weather 0.1.5-dev.6](https://github.com/xpotato-mc/principia-weather/tree/v0.1.5-dev.6) の `./gradlew weatherSources` で生成したZIPを使用します。更新時はソースとLICENSEを照合し、gradle.properties の weather_source_version と weather_sha256 を更新してください。開発中は `-PweatherDir=../principia-weather` でローカルソースを指定できます。

Core 0.1.13-dev.2 用に依存版を変更した配布物は weather_version で 0.1.6-dev.2 と区別します。
