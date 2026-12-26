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

紙・ガラス・銅の各2仕様の物性値はテスト専用。墨の適性の下限もテスト用の仮値。サバイバルでの晒し紙の入手経路、加工設備、Fabric 対応は今後の作業。

design と core を隣り合わせに置き、design の検証環境で次のコマンドを実行すると試験データを比較できる。

```bash
set -o pipefail
python -B ../design/materials/validate.py | python tools/export_fixture.py | diff -u domain/src/contract/resources/materials.tsv -
```

## 手に持った素材を調べる

開発クライアントでワールドを開き、メインハンドにアイテムを持って `/xpmaterial` を実行する。サーバーが所持品を読み取り、実行者だけに結果を返す。アイテムやレシピは変更しない。

| 入力 | 結果 |
|---|---|
| 紙、ガラス、銅インゴット | 順に mat:paper_plain、mat:glass_raw、mat:cu_standard を規格として確定 |
| 晒し紙 | mat:paper_washed |
| 未対応の規格IDを明示したもの | UNKNOWN_SPEC。標準品への読み替えを止める |
| 固有定義がなく c:ingots/copper または c:glass_blocks/colorless に該当 | 材料候補を表示。品質、寸法、回収量は未確定 |
| 複数のタグが異なる材料を示す | CONFLICT |
| 空の手、登録のないアイテム | EMPTY、UNREGISTERED |
| 金床での改名など未対応の変更があるもの | UNSUPPORTED_STATE |

規格指定がない標準状態では固有定義を優先する。無色ガラスの組成はタグから確定できないため、ソーダ石灰ガラスは候補に留める。コマンドの戻り値は規格確定時だけ 1。物性値は試験用のためゲームには読み込まない。

## 紙の保存形式 v1

普通紙は従来どおり minecraft:paper のまま扱う。晒し紙だけに Data Component `xpotato_core:material_spec_v1` を付け、値を文字列 `mat:paper_washed` とする。規格の識別子は保存後も同じ意味で使い続ける。物性表、改訂番号、製造時刻、個体番号、工程一覧は保存しない。別々に作った晒し紙は同じスタックに入る。

検証用ワールドでコマンド権限がある場合、次のコマンドで晒し紙を出し、手に持って `/xpmaterial` で確認できる。サバイバル用の加工レシピはまだない。

```mcfunction
/give @s minecraft:paper[xpotato_core:material_spec_v1="mat:paper_washed"] 2
```

- v1 の値は最大128文字。未対応の文字列も形式内なら保持し、加工を拒否する。普通紙には明示的な規格IDを付けない。
- 晒し紙の規格は紙だけに適用する。他のアイテムに付けた場合や追加の変更がある場合は UNSUPPORTED_STATE とする。
- 試験は樽の一時NBTファイルとネットワーク用コーデックの往復を含む。MODを外した環境での復元、古い形式への変換、実クライアントの接続は未検証。

### サーバー上の自動試験

`./gradlew :neoforge:runGameTestServer` で素材判定、加工、保存の3件を実行する。試験サーバーだけが試験用タグ、素材表、加工設備を読み込む。以前の -PgameTests は不要。Gradle は起動前に前回のログを消し、今回のログに3件の完了記録と必須テストの合格記録があることを確認する。試験ワールドは neoforge/build/gametest に置く。

## 単一ブロックでの即時加工

試験では樽の先頭2枠を使う。標準墨への適性が3以上の紙を1枚消費し、印刷済みの紙を1枚出力する。通常の紙は適性0、試験用の晒し紙は3。入力は通常の規格判定を使い、印刷済みの出力だけを試験用の名前で区別する。

- 設備の実装は固定の加工規則ごとに SingleBlockPort を所有する。通常はサーバースレッドで processOne() を呼ぶ。
- prepare() は入力、出力余地、変更連番、設備の世代と定義版を記録する。tryCommit() が受け付けるのは同じポートが同じ tick に発行した直近の計画だけ。失敗時は再観測する。
- 実装側で入出力の変更を連番に反映し、確定時は新しい枠を組み立てて一括で交換する。観測中にチャンクのロードを要求しない。
- 対象は1対1の即時加工。複数設備間の取引、長時間加工、異常終了時の復旧は対象外。通常プレイ用の設備やレシピはまだ登録していない。
