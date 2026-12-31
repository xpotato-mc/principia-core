# Material Lib の固定版

[Material Lib 0.2.0-dev.1](https://github.com/xpotato-mc/material-lib/commit/2f03882e216818237f19937f1274c8cc7d4677d3) の NeoForge JAR をそのまま使用します。Core のビルド時に SHA-256 を確認します。Core JAR には取り込まず、開発実行とローカル Maven にも同じ JAR を渡します。

更新時は Material Lib 側で `./gradlew clean build publish` と `python3 tools/check_mods.py` を実行し、build/mods の NeoForge 版を差し替え、gradle.properties の lib_version と lib_sha256 を更新します。Core 側で契約試験、外部利用試験、GameTest と `python3 tools/check_split.py` を実行してください。

## Weather の固定版

[Weather 0.1.5-dev.6](https://github.com/xpotato-mc/principia-weather/tree/v0.1.5-dev.6) の `./gradlew weatherSources` で生成したZIPを使用します。更新時はソースとLICENSEを照合し、gradle.properties の weather_source_version と weather_sha256 を更新してください。開発中は `-PweatherDir=../principia-weather` でローカルソースを指定できます。

Core 0.1.13-dev.1 用に依存版を変更した配布物は weather_version で 0.1.6-dev.1 と区別します。
