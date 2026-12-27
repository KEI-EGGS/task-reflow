# フォント

画面の文字に使う Zen Maru Gothic を，アプリと一緒に配るために置いている．

| ファイル | 太さ |
|---|---|
| `ZenMaruGothic-Medium.woff2` | 500（本文） |
| `ZenMaruGothic-Bold.woff2` | 700（見出し，ボタン） |

## 出どころとライセンス

- 配布元：https://github.com/google/fonts/tree/main/ofl/zenmarugothic
- 作者：The Zen Maru Gothic Project Authors
- ライセンス：SIL Open Font License 1.1（`OFL.txt`）．ファイルを含めて配ってよい

## 元のファイルから変えたこと

2 つある．手を加えたファイルを同じ名前で配ることは，ライセンスで認められている（このフォントは名前を予約していない）．

### 1. 収録する文字を絞った

元のファイルは 1 つの太さで 3.6 MB ある．読み込みを軽くするため，収録する文字を絞って woff2 にした．

残した文字（3581 字）：

- 英数字と記号（ASCII）
- JIS X 0208 の 1〜8 区（記号，ひらがな，カタカナ，全角の英数字など）
- JIS X 0208 の 16〜47 区（第一水準の漢字）

ここに無い文字は，その字だけ端末のフォントで出る．
第二水準の漢字まで入れると 1 つの太さで 1.5 MB になり，絞らない場合とほとんど変わらない．

### 2. 数字の幅を揃えた

元のフォントは，数字ごとに幅が違う（「1」は 398，「0」は 503．1000 が全角 1 字ぶん）．
幅の揃った数字に切り替える機能（tnum）も入っていないので，CSS の `font-variant-numeric: tabular-nums` は効かない．
そのままだと，時刻が縦に並んだときに桁がずれる．

0〜9 の 10 字の幅を，いちばん広い「8」（509）に合わせて 510 に揃え，字を幅の中央に置き直した．字の形は変えていない．

## 作り直すとき

fonttools と brotli を入れた Python で行う．まず，残す文字を並べたテキストを渡して絞る．

    pyftsubset ZenMaruGothic-Medium.ttf --text-file=chars.txt \
      --layout-features='*' --flavor=woff2 \
      --output-file=ZenMaruGothic-Medium.woff2

次に，数字の幅を揃える．

    from fontTools.ttLib import TTFont

    WIDTH = 510
    font = TTFont('ZenMaruGothic-Medium.woff2')
    cmap, hmtx, glyf = font.getBestCmap(), font['hmtx'], font['glyf']
    for ch in '0123456789':
        name = cmap[ord(ch)]
        advance, lsb = hmtx[name]
        shift = round((WIDTH - advance) / 2)
        glyf[name].coordinates.translate((shift, 0))
        glyf[name].recalcBounds(glyf)
        hmtx[name] = (WIDTH, lsb + shift)
    font.flavor = 'woff2'
    font.save('ZenMaruGothic-Medium.woff2')
