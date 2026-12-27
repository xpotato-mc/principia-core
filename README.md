# Principia Core

[Principia 開発ロードマップ](https://github.com/xpotato-mc/.github/blob/main/ROADMAP.md)

Minecraft Java Edition 1.21.1 向けの共通基盤。設計仕様は [design](https://github.com/xpotato-mc/design) で管理する。

## シリーズ構成

| 表示名 | 分野 | 状況 |
|---|---|---|
| Principia | 素材規格・加工の共通基盤 | 実装済み |
| [Principia: Insight](https://github.com/xpotato-mc/principia-insight) | ユーティリティ | 単独導入可。検索、HUD、一括破壊、回収 |
| [Principia: Weather](https://github.com/xpotato-mc/principia-weather) | 地域の気象と暦 | Core が必須。Artisans は Weather を必要とする。Cultivation は単独で利用可 |
| Principia: Artisans | 蒸気機関以前の手工業 | [水車と風車でまとめて精米](docs/workshop-power.md)。 [手回し精米機](cultivation/rice.md)、製紙槽と[手動圧搾機](artisans/press.md)を実装済み。[筆と墨で地点を記録](artisans/writing.md) |
| Principia: Cultivation | 農業 | [節からの増殖](cultivation/cane.md)、[水田での稲作](cultivation/rice.md)、矮性リンゴ |
| Principia: Ferment | 発酵・醸造 | [糖蜜の発酵](ferment/README.md) |
| Principia: Vitalis | 生活 | [任意の体感表示](vitalis/README.md) |

今後の分野名は Hearth（調理）、Foundry（工業）、Dynamics（機械・電気）、Arcana（魔術）、Onmyō（呪術）、Mastery（戦闘技能）、Celestia（天文学）とする。各分野の表示名には共通の「Principia: 」を付ける。

### 旧ビルドからの更新

| 旧ファイル名 | 新ファイル名 | 維持する MOD ID |
|---|---|---|
| `xpotato-core-*.jar` | `principia-core-*.jar` | `xpotato_core` |
| `xpotato-paper-*.jar` | `principia-artisans-*.jar` | `xpotato_paper` |

Artisans 0.1.7-dev には同じ配布セットの Weather と Core が必要。旧 JAR は対応する新 JAR に置き換える。同じ MOD ID の新旧ファイルを同時に置かない。製紙槽の登録名 `xpotato_paper:vat` と晒し紙の規格 `mat:paper_washed` は変わらない。

## 開発と検証

JDK 21 を使い、リポジトリ直下で実行する。Windows では ./gradlew を .\gradlew.bat に読み替える。

- `./gradlew -Ppure clean check` で domain、cultivation、ferment、vitalis の契約テストを実行する。Gradle 本体の取得後はオフラインでも実行できる。
- `./gradlew :neoforge:build :weather:build :artisans:build :cultivation:build :ferment:build :vitalis:build` で neoforge/build/libs、weather/build/libs、artisans/build/libs、cultivation/build/libs、ferment/build/libs、vitalis/build/libs にそれぞれ JAR を生成する。
- `./gradlew :neoforge:runClient` で Core、Weather、Artisans、Cultivation、Ferment、Vitalis を起動する。Insight の併用試験は [Insight の手順](https://github.com/xpotato-mc/principia-insight#readme) を参照。Core は 0.1.9-dev、Weather は 0.1.2-dev、Artisans は 0.1.7-dev、Cultivation は 0.1.6-dev、Ferment と Vitalis は 0.1.0-dev。Insight は対応するベータ版を使用する。

### 他のプロジェクトから利用する

- Java 21 だけで物性を扱う場合は [Material Lib](https://github.com/xpotato-mc/material-lib) で `./gradlew publish` を実行し、`dev.xpotato.mc:materials:0.1.6-dev` を参照する。Minecraft は不要。Lib を mods に入れる必要はない。
- NeoForge 21.1.268 で加工や保存も使う場合は `./gradlew :neoforge:publish` を実行し、`dev.xpotato.mc:core-neoforge-1.21.1:0.1.9-dev` を参照する。利用側で NeoForge を設定し、実行時には Core を導入する。Artisans と Insight は任意。Core は Lib を含むので、Lib の重複同梱を避ける。
- 出力先は build/maven。CI の xpotato-maven も同じ構造で、展開先を Maven リポジトリに指定できる。常設レジストリへの公開は行わない。
- `./gradlew -p examples/consumer run` で、発行したものを別プロジェクトから検証する。

Lib の更新は [固定版の更新手順](vendor/README.md) を参照。クラウドではセットアップ時に JDK と依存を用意し、編集後に上記のテストを実行する。CI は Java と NeoForge を別々に検証する。

## 並行開発中の機能

- [実測資料に基づく参照値](https://github.com/xpotato-mc/material-lib#readme) は Lib と Core から利用できる。試験用の合成値とは別に管理する。
- [栽培・製糖・醸造](docs/cultivation-ferment.md) の生育、収穫、加工、途中保存を Java で検証中。現時点では実際のワールドに作物・設備は追加しない。
- [Vesper](https://github.com/xpotato-mc/vesper-shaders) が照明・天体の設計、動的光源の試作、診断パック LightProbe を管理する。サーバーの遮光試験のみ Core に残す。
- アイテムとブロックのベース画像は16×16 px。CI で `python3 tools/check_textures.py` を実行する。

## 実装範囲

| モジュール | 現在の責務 |
|---|---|
| [Material Lib](https://github.com/xpotato-mc/material-lib) | 不変の素材カタログ、物性値と単位、試験用 TSV の読込 |
| domain | 1入力の品質判定、入力や定義の変更による計画の無効化 |
| common | ゲーム側と加工判定をつなぐインターフェース |
| artisans | 製紙槽、操作ガイド、製紙レシピ |
| neoforge | MOD のエントリーポイントと配布用 JAR の構成 |

紙・ガラス・銅の各2仕様の物性値はテスト専用。Artisans の墨適性は筆記判定と検索に暫定スコアを使用。Fabric 対応は今後の作業。

## 製紙槽で晒し紙を作る

Minecraft 1.21.1、NeoForge 21.1.268 で遊ぶ場合、クライアントとサーバーの mods に同じビルドの Core、Weather、Artisans の JAR を入れる。Principia 単独では製紙槽を追加しない。バニラの製紙レシピも引き続き使える。

1. 作業台の左右の列を板材で埋め、中央に棒、下段中央に銅インゴットを置く。
2. 設置した製紙槽を水入りバケツで右クリックする。空バケツが戻る。
3. 通常のサトウキビを3本以上持って右クリックする。3本を使い、水晒し100 tick、乾燥160〜200 tick の順に進む。20 TPS なら合計13〜15秒。温暖で乾燥した外気で短縮し、旧仕込みは合計15秒を維持する。所要時間と必要数は調整用の初期値。
4. 白い紙が見えたら素手で右クリックして晒し紙3枚を受け取る。通常の紙を使うレシピにも消費されるので注意。

途中で素手を使うと一時停止、もう一度で再開。稼働中の tick だけを数え、強制ロードや経過時間の加算は行わない。通常の撤去時は加工途中ならサトウキビ、完成後なら晒し紙を落とす。水は戻らない。保存形式が未知の場合は操作とプレイヤーによる採掘を拒否する。爆発やコマンドによる撤去では保護できないため、対応版で開く。異常終了時の巻き戻りは保証しない。

### 製紙槽の表示とキー設定

製紙槽に照準を合わせると、HUD に工程、進捗、残り時間の目安が出る。確認だけなら右クリックは不要。K で手順と設定を開き、Esc で閉じる。製紙槽に照準を合わせて開くと加工状態も確認できる。画面を開いても加工は進む。手順画面のボタンで HUD の表示を切り替える。設定はクライアントごとに保存する。

ほかの MOD とキーが重なる場合は「設定 → 操作設定 → キー割り当て → Principia」で変更する。未割り当てでも製紙槽の基本操作は可能。

サーバーからの表示用データは工程・経過 tick・一時停止フラグの3項目。チャンクの受信時と操作による変更時、工程の切り替え時、稼働中の20 tickごとに同期する。クライアントは完了を予測せず、最後に受け取った状態を表示する。

## 設計データの照合

`design` と `principia-core` を同じ親ディレクトリに置く。design の検証環境を有効にし、`principia-core` 直下で以下を実行して試験データを比較する。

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

検証用ワールドでコマンド権限がある場合、次のコマンドで晒し紙を出し、手に持って `/xpmaterial` で確認できる。

```mcfunction
/give @s minecraft:paper[xpotato_core:material_spec_v1="mat:paper_washed"] 2
```

- v1 の値は最大128文字。未対応の文字列も形式内なら保持し、加工を拒否する。普通紙には明示的な規格IDを付けない。
- 晒し紙の規格は紙だけに適用する。他のアイテムに付けた場合や追加の変更がある場合は UNSUPPORTED_STATE とする。
- 試験は樽の一時NBTファイルとネットワーク用コーデックの往復を含む。MODを外した環境での復元、古い形式への変換、実クライアントの接続は未検証。

### サーバー上の自動試験

`./gradlew :neoforge:runGameTestServer` で素材判定、加工、保存、金属加工、製紙槽、石壁の遮光の6件を実行する。試験サーバーだけが試験用タグ、素材表、樽を使う模擬設備を読み込む。以前の -PgameTests は不要。Gradle は起動前に前回のログを消し、今回のログに6件の完了記録と必須テストの合格記録があることを確認する。試験ワールドは neoforge/build/gametest に置く。

## 単一ブロックでの即時加工

試験では樽の先頭2枠を使う。標準墨への適性が3以上の紙を1枚消費し、印刷済みの紙を1枚出力する。通常の紙は適性0、試験用の晒し紙は3。入力は通常の規格判定を使い、印刷済みの出力だけを試験用の名前で区別する。

- 設備の実装は固定の加工規則ごとに SingleBlockPort を所有する。通常はサーバースレッドで processOne() を呼ぶ。
- prepare() は入力、出力余地、変更連番、設備の世代と定義版を記録する。tryCommit() が受け付けるのは同じポートが同じ tick に発行した直近の計画だけ。失敗時は再観測する。
- 実装側で入出力の変更を連番に反映し、確定時は新しい枠を組み立てて一括で交換する。観測中にチャンクのロードを要求しない。
- SingleBlockPort の対象は1対1の即時加工。複数設備間の取引、長時間加工、異常終了時の復旧は対象外。即時加工用の設備やレシピは通常プレイにはまだ登録していない。

## 金属加工のレシピと端数

サーバーのデータパックで `data/<namespace>/xpotato_core/metal/<path>.json` を読み込む。ID は `<namespace>:<path>`。例は [銅の圧延](neoforge/src/gameTest/resources/data/test/xpotato_core/metal/roll.json) を参照。テスト用の樽と製品の代用品は配布 JAR に含めない。通常の樽で加工は発生しない。

1回に同一金属の原料1個を使う。量は整数 MU。歩留まりは製品に配分する量を投入量で割って求める。

| キー | 内容 |
|---|---|
| revision、machine、min_tier | 定義版、機種ID、最低設備等級。版と等級は1以上 |
| metal、input、product、scrap | 金属と原料・製品・端材の規格ID。設備側で対応する実物と1個分の量を確認する |
| input_mu | 原料1個分の量 |
| product_mu、scrap_mu、loss_mu | 製品向け、端材向け、損失。和が input_mu に一致すること |
| product_size_mu、scrap_size_mu | 製品1個分と端材1個分の量。どちらも正の整数 |

すべてのキーが必須。サーバー起動時と `/reload` で検証する。小数、負値、重複項目、未知のキー、収支不一致は拒否する。不正な定義が1件でもあれば初回起動は失敗する。稼働中に再読み込みが失敗した場合は直前の正常なレシピ表を維持する。端材の発生量が0のレシピでも端材規格と専用枠を用意する。

試験値では銅1個の144 MUから板向け108 MU、端材18 MU、損失18 MU。1回目は板0枚と端材1個を出し、設備に108 MUを残す。4回で板3枚と端材4個、損失72 MU、残量0 MUになる。どちらかの完成品が出力枠に収まらない場合、指定した一括処理を丸ごと見送る。

MetalPort はサーバー側で設備専用の3枠を即時更新する。端数はブロックエンティティの `NeoForgeData` 内の `xpotato_core:metal_carry` に保存する。1設備で保持できるのは1定義分。ID、版、規格、配分量などのいずれかが変わると、残量を保持して加工を停止する。旧定義に戻して端数を使い切れば切り替えられる。撤去時の回収、端数の別定義への移行、食品の成分収支、長時間加工は未対応。

## サトウキビの圧搾と製紙

![手動圧搾機の底・側面・上面と、バガス・サトウキビ汁・糖蜜](docs/press.png)

サトウキビ3本を[手動圧搾機](artisans/press.md)に入れ、素手で製品を順に取り出す。バガスから普通紙1枚、糖汁から砂糖2個と糖蜜1個を作れる。紙が目的なら従来どおり3本から普通紙3枚、製紙槽なら晒し紙3枚を作れる。

小規模な作業と量産で必要な広さや操作は[工房の設計案](docs/workshop.md)にまとめている。

## 地下資源42種

[設計版 3e5790e の資源表](https://github.com/xpotato-mc/design/blob/3e5790e/resources/catalog.csv)の35種に7種を加えた全42種に通常岩、深層岩、原鉱、原鉱ブロックを用意した。原鉱9個を作業台で1ブロックにまとめ、元の9個に戻せる。クリエイティブの天然ブロック、材料、建築ブロックで確認できる。石のツルハシ以上で原鉱、シルクタッチなら鉱石ブロックを取得する。幸運は原鉱のみに適用する。新規チャンクで自然生成する。生成済みチャンクの再生成は行わない。

設計上の `phosphate_rock` はゲーム内で `xpotato_core:phosphate_ore`、`xpotato_core:deepslate_phosphate_ore`、`xpotato_core:raw_phosphate` を使う。全42種に `c:ores` と `c:raw_materials` の対応するタグを提供する。

### 16×16テクスチャ

![各組は通常岩・深層岩・原鉱・原鉱ブロックの順](docs/ores.png)

左上から表の順に、各組は通常岩、深層岩、原鉱、原鉱ブロック。[鉱床の形状・共産・互換性](docs/deposits.md)を参照。

| 1列 | 2列 | 3列 | 4列 | 5列 |
|---|---|---|---|---|
| スズ鉱石 | リン鉱石 | ボーキサイト | 亜鉛鉱石 | 鉛鉱石 |
| 銀鉱石 | ニッケル鉱石 | クロム鉄鉱 | マンガン鉱石 | タングステン鉱石 |
| モリブデン鉱石 | コバルト鉱石 | イルメナイト | リチウム鉱石 | 黒鉛 |
| 自然硫黄 | 蛍石 | 岩塩 | カリ鉱石 | 石膏 |
| 石灰岩 | ドロマイト | 珪砂 | カオリン | 長石 |
| 雲母 | 黄土 | 白金鉱石 | 希土類鉱石 | マグネサイト |
| ジルコン | ざくろ石 | コランダム | 緑柱石 | ホウ酸塩鉱石 |
| 黄鉄鉱 | 黄銅鉱 | 辰砂 | ウラン鉱石 | 閃亜鉛鉱 |
| 方鉛鉱 | 硝石 | | | |

模様は角柱、板状結晶、粒、割れ目、立方体、帯、脈、細砂の8種類。配置と明暗も変え、色だけに頼らず見分けられるようにする。ゲーム向けの図案で、実物の鉱物同定には使えない。黄鉄鉱には金に近い黄銅色と角ばった結晶を組み合わせた。

Node.js 22 以降で `node tools/ore_textures.mjs --check` を実行すると、42種の配置マスクの重複と画像の一致を検査する。引数なしで168枚と見本を再生成する。登録・分布・タグ・レシピは `python3 tools/ore_generation.py` で同じ資源表から生成する。

Material Lib 0.1.6-dev は14素材の比熱・熱伝導率、湿り空気の密度計算、単体16元素の密度と融点を提供する。含有元素から鉱石そのものの物性を推定する処理は含まない。

熱交換は `HeatExchange.tick` で有限の二物体を1 tick ずつ扱う。熱容量は質量と比熱の積。熱コンダクタンスと温度差から移動量を求め、平衡温度で止める。どちらかが停止中なら移動量はゼロ。接触順と両側の一括更新は呼び出す設備が担当する。相変化やワールド全体の熱拡散は扱わない。

### 鉱石の生成と他MODとの調整

スズは Y −16〜96、鉛は Y −48〜48 で山岳と吹きさらしの丘、リン鉱石は Y 24〜80 で海岸・海洋・河川に多く分布する。この3種は地上バイオームで各1回、対象地域でさらに2回配置を試す。[全42種の分布と試行数](docs/minerals.md)は調整中。砂鉱帯では砂・赤い砂・砂利も置換対象に含む。除外するバイオームは xpotato_core:no_geology に追加する。

[重複の自動検出と個別設定](docs/ore-policy.md)は Core 優先が既定。他MODの設定は変更しない。外部の供給元を優先する場合は CI の optional-geology-overrides から 該当する `disable-core-<設定キー>.zip` を取り出し、ワールドのデータパックとして有効化してから新しい地域を生成する。外部MOD未導入の場合は対象鉱種が生成されなくなる。

### 計器と生活モデル

Weather の温湿度計・風向風速計・暦は手に持って使用する。地域の外気を示し、室温や炉の温度は測定しない。Vitalis は任意導入。`/vitalis on` で試算の表示を開始する。ダメージは与えない。

### 林産物と果樹

Cultivation 0.1.6-dev では平原、森林、花の森、草地の新規チャンクに開花した矮性リンゴ樹がまれに出現する。土の上に移植し、頭上を空けて明るい場所で育てる。完熟時は空の手で右クリックすると木を残して収穫できる。従来の接ぎ木レシピも利用可能。

Core の TimberBinding は燃える原木と c:logs/ubame_oak タグから樹種を判別する。Strata は任意。重量・乾燥・窯の工程をタグから推測しない。RiverFlow.Source は次元ごとの流向と基準流量を参照するための API。地形提供者がない地点は未判定で返す。水車との連携は今後の作業。
