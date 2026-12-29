# Material Lib の固定版

[material-lib 69ef383](https://github.com/xpotato-mc/material-lib/commit/69ef383e78f96888fb3b6023ec4a812b6d9df145) の [Maven 成果物](https://github.com/xpotato-mc/material-lib/actions/runs/52091281365) に含まれる sources JAR をそのまま保存する。Core 単独の checkout で外部の非公開リポジトリを読まずにビルドできる。

1. 物性や API は material-lib で変更し、版を更新する。Java 21 の単体試験と外部利用試験を確認する。
2. 新しい配布物の sources JAR とそのコミットの src/main/java を照合し、旧 JAR を置き換える。ここで直接コードを編集しない。
3. gradle.properties の lib_version と lib_sha256、上記の出典を更新する。
4. `./gradlew -Ppure clean check` と `./gradlew :neoforge:build :weather:build :artisans:build :neoforge:runGameTestServer` を実行する。domain が検証済みソースをコンパイルし、Core に1回だけ同梱する。

## Weather の固定版

[Weather 0.1.4](https://github.com/xpotato-mc/principia-weather/tree/v0.1.4) の `./gradlew weatherSources` で生成したZIPを使用します。更新時はソースとLICENSEを照合し、gradle.properties の weather_version と weather_sha256 を更新してください。開発中は `-PweatherDir=../principia-weather` でローカルソースを指定できます。
