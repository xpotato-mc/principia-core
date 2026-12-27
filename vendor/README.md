# Material Lib の固定版

[material-lib 7937879](https://github.com/xpotato-mc/material-lib/commit/7937879a5d1358d1d03e327db39a4a5ee9e297b9) の [Maven 成果物](https://github.com/xpotato-mc/material-lib/actions/runs/52047400635) に含まれる sources JAR をそのまま保存する。Core 単独の checkout で外部の非公開リポジトリを読まずにビルドできる。

1. 物性や API は material-lib で変更し、版を更新する。Java 21 の単体試験と外部利用試験を確認する。
2. 新しい配布物の sources JAR とそのコミットの src/main/java を照合し、旧 JAR を置き換える。ここで直接コードを編集しない。
3. gradle.properties の lib_version と lib_sha256、上記の出典を更新する。
4. `./gradlew -Ppure clean check` と `./gradlew :neoforge:build :weather:build :artisans:build :neoforge:runGameTestServer` を実行する。domain が検証済みソースをコンパイルし、Core に1回だけ同梱する。

## Weather の固定版

[Weather 71a5b2c](https://github.com/xpotato-mc/principia-weather/commit/71a5b2cfbc85e1c4f90cd55e683968beac1e8276) の [weather-sources](https://github.com/xpotato-mc/principia-weather/actions/runs/52047514997) を使用。更新時は ZIP と src/main、src/runtime の各ファイルを照合し、weather_version、weather_sha256 と出典を更新する。開発時は -PweatherDir=../principia-weather で隣のリポジトリを使用できる。配布前には固定版でビルドする。
