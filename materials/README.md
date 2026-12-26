# Materials Lib の参照物性

Java 21 から `ReferenceCatalog.catalog()` で共有の不変カタログを取得できる。初回アクセスで一度だけ生成し、外部通信は行わない。

```java
import dev.xpotato.mc.materials.ReferenceCatalog;

var catalog = ReferenceCatalog.catalog();
var density = catalog.lookup("mat:cu_reference", "mat:density").orElseThrow();
var url = ReferenceCatalog.sourceUrl(density.source()).orElseThrow();
```

## 採用範囲

- `mat:density` は室温の固体の密度。条件 ID は `mat:solid_room_temperature`。出典の g/cm³ に 1,000 を乗じて `kg/m3` に換算する。室温の数値は固定しない。
- `mat:melting_point` は単体の固液相転移温度。条件 ID は `mat:element_phase_transition`。出典のケルビン値を `K` として収録する。圧力の記載がないので、加圧・減圧時の値は推定しない。
- 規格は参照用。合金、鉱石、粉体や鋳造品、ゲーム内ブロックへの自動割当は行わない。1ブロックの寸法から金属の充填率やアイテム質量は決まらない。
- 抵抗率や紙の筆記適性などの未登録値は空の Optional を返す。試験用の合成値を補完に使わない。

## 出典

Royal Society of Chemistry の Periodic Table 各元素ページの Fact box を2026年12月27日に参照。いずれも資料値。出典 ID から該当ページを取得できる。

| 規格 ID | 素材 ID | 出典 ID |
|---|---|---|
| mat:al_reference | mat:aluminium | [rsc:aluminium](https://periodic-table.rsc.org/element/13/aluminium) |
| mat:fe_reference | mat:iron | [rsc:iron](https://periodic-table.rsc.org/element/26/iron) |
| mat:cu_reference | mat:copper | [rsc:copper](https://periodic-table.rsc.org/element/29/copper) |
| mat:sn_reference | mat:tin | [rsc:tin](https://periodic-table.rsc.org/element/50/tin) |
| mat:au_reference | mat:gold | [rsc:gold](https://periodic-table.rsc.org/element/79/gold) |
| mat:pb_reference | mat:lead | [rsc:lead](https://periodic-table.rsc.org/element/82/lead) |

## 検証

リポジトリ直下で `./gradlew -PlibOnly :materials:check` を実行する。値、単位、条件、出典、未登録値、共有データの不変性を検証する。データ変更時はカタログ改訂番号と試験を更新する。別カタログへの切替時は呼び出し側で計画を破棄する。改訂番号はカタログごとに管理される。
