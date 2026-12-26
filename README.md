# xpotato-mc/core

Minecraft Java Edition 1.21.1 向けの共通基盤。設計仕様は [design](https://github.com/xpotato-mc/design) で管理する。

## 開発と検証

JDK 21 を使い、リポジトリ直下で実行する。Windows では ./gradlew を .\gradlew.bat に読み替える。

- `./gradlew -Ppure clean check` で materials と domain の契約テストを実行する。Gradle 本体の取得後はオフラインでも実行できる。
- `./gradlew :neoforge:build` で共通クラスを含む JAR を neoforge/build/libs に生成する。初回は Gradle Plugin Portal、NeoForged、Mojang などへの接続が必要。
- `./gradlew :neoforge:runClient` で開発用クライアントを起動する。画面を利用できる端末で実行する。

クラウドではセットアップ時に JDK と依存を用意し、編集後に上記のテストを実行する。CI は Java と NeoForge を別々に検証する。

## 実装範囲

| モジュール | 現在の責務 |
|---|---|
| materials | 不変の素材カタログ、物性値と単位、試験用 TSV の読込 |
| domain | 1入力の品質判定、入力や定義の変更による計画の無効化 |
| common | ゲーム側と加工判定をつなぐインターフェース |
| neoforge | MOD のエントリーポイントと配布用 JAR の構成 |

紙・ガラス・銅の各2仕様はテスト専用。墨の適性の下限もテスト用の仮値。実ゲームへの素材登録、加工設備、Fabric 対応は今後の作業。

design と core を隣り合わせに置き、design の検証環境で次のコマンドを実行すると試験データを比較できる。

```bash
set -o pipefail
python -B ../design/spec/materials/validate.py | python tools/export_fixture.py | diff -u domain/src/contract/resources/materials.tsv -
```
