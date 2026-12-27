# Material Lib の固定版

[material-lib b84f534](https://github.com/xpotato-mc/material-lib/commit/b84f534707b7395ec38a1d73f881022fed07e495) の [Maven 成果物](https://github.com/xpotato-mc/material-lib/actions/runs/52029057264) に含まれる sources JAR をそのまま保存する。Core 単独の checkout で外部の非公開リポジトリを読まずにビルドできる。

1. 物性や API は material-lib で変更し、版を更新する。Java 21 の単体試験と外部利用試験を確認する。
2. 新しい配布物の sources JAR とそのコミットの src/main/java を照合し、旧 JAR を置き換える。ここで直接コードを編集しない。
3. gradle.properties の lib_version と lib_sha256、上記の出典を更新する。
4. `./gradlew -Ppure clean check` と `./gradlew :neoforge:build :artisans:build :neoforge:runGameTestServer` を実行する。domain が検証済みソースをコンパイルし、Core に1回だけ同梱する。
