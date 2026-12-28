# task-reflow

週のタスクを「時間の上に置く」ためのタスク管理アプリ．
ToDo リストと違い，稼働時間と固定イベントの **合間にタスクを流し込む（reflow）** ことを目標にしている．

**公開 URL：** https://task-reflow.onrender.com
（無料プランのため，しばらくアクセスが無いと停止する．最初の表示に 45 秒ほどかかる）

![週の画面．7 列の上にその日のタスク，下に時間軸と予定が並ぶ](readme-images/week.png)

（画像はどれも見本のデータ）

## いまできること（Phase A・B）

### 週の画面

- 月曜はじまりの 7 列で今週を出す．各列は上から，その日のタスクの一覧と，0:00〜24:00 の時間軸
- ← → で前後の週へ移る．「今週へ」で戻る．今日は日付がオレンジの丸で囲まれ，現在時刻に青い線が出る
- 時間軸には，稼働時間を明るい帯で，予定をブロックで出す．時間の重なる予定は横に並ぶ
- タスクはオレンジ，予定は黄緑で出す．毎週の予定から作られた予定には，印（↻）と左端の帯が付く
- 開いたときは，稼働時間の始まる少し前までスクロールした状態になる

### タスク

- 列の空き領域か上部の「＋ 追加」からモーダルで追加する．日付は変更でき，表示中の週の外にも置ける
- 完了チェックと削除．削除は確認してから消す
- タスクはまだ時間軸には置かない．列の一覧のまま（時間軸への配置は Phase C）

### 予定

- 単発の予定は，追加モーダルの「予定」タブか，時間軸の空いている所を押して追加する．押した位置の時刻（30 分単位）が開始に入る
- ブロックを押すと詳細が開き，そこから編集と削除ができる．削除は確認してから消す
- 毎週の予定（繰り返し予定）は設定画面で登録する．各週の予定は，その週を開いたときにサーバーが作る
- 繰り返し予定から作られた予定を週の画面で編集すると，その日の 1 件だけが変わり，毎週の予定からは外れる
- 繰り返し予定を編集すると，今日以降の予定が新しい内容になる．過去の予定は変わらない
- 繰り返し予定を消すと，今日以降の予定が消える．過去の分は単発の予定として残る

| 予定の追加 | 予定の詳細（毎週の予定から作られたもの） |
|---|---|
| ![追加のモーダルの「予定」タブ．日付・開始・終了・予定名・説明を入れる](readme-images/add.png) | ![予定の詳細．「この日だけ削除」と「編集」のボタンがある](readme-images/detail.png) |

### 設定

- 稼働時間：曜日ごとに「作業する」かどうかと開始・終了を 7 列で編集し，1 つのボタンでまとめて保存する
- 繰り返し予定：曜日ごとの 7 列にカードで並ぶ．「＋ 追加」で足し，カードを押すと編集と削除ができる

![設定の稼働時間．曜日ごとに開始と終了を入れる](readme-images/settings-hours.png)

![設定の繰り返し予定．曜日ごとの列にカードが並ぶ](readme-images/settings-recurring.png)

### 共通

- 入力の検証エラーは項目の下に出て，モーダルは閉じない
- 操作結果を左下の通知で知らせる．週の外に追加したときは「その週へ移動」で飛べる

## 構成

```
frontend/   React 19 + TypeScript + Vite
backend/    Spring Boot 4 (Java 21) + PostgreSQL
Dockerfile  3 段ビルド．フロントの成果物を Spring Boot の static/ に入れ，jar 1 つで配信する
```

| | |
|---|---|
| アプリ | Render（Web Service・無料プラン） |
| DB | Neon（PostgreSQL・無料プラン） |
| 配信 | フロントとバックエンドを同一オリジンで配信するので CORS の設定が要らない |

### API

```
GET    /api/tasks?from=&to=          期間のタスク一覧（両端を含む．from > to は 400）
POST   /api/tasks                    追加（Bean Validation．項目ごとのエラーを返す）
PUT    /api/tasks/{id}               更新
DELETE /api/tasks/{id}               削除

GET    /api/work-hours               設定済みの稼働時間（未設定の曜日は含まない）
PUT    /api/work-hours/{dayOfWeek}   その曜日の稼働時間を登録．既にあれば置き換える
DELETE /api/work-hours/{dayOfWeek}   その曜日を未設定に戻す

GET    /api/fixed-events?from=&to=   期間の予定一覧．繰り返し予定をこの期間まで展開してから返す
POST   /api/fixed-events             単発の予定を追加
PUT    /api/fixed-events/{id}        その 1 件だけ更新．繰り返し由来なら定義から切り離して単発にする
DELETE /api/fixed-events/{id}        その 1 件だけ削除（繰り返し由来でも同じ）

GET    /api/recurring-events         繰り返し予定の定義の一覧
POST   /api/recurring-events         定義を追加
PUT    /api/recurring-events/{id}    定義と今日以降の予定を更新．曜日が変わるときは今日以降を作り直す
DELETE /api/recurring-events/{id}    定義と今日以降の予定を削除．過去の予定は単発として残す
```

曜日（`dayOfWeek`）は 0:日曜 〜 6:土曜．画面は月曜はじまりなので，フロントが送るときに変換する．

### フロントの構成

```
src/
├── index.css               見た目の値（色・余白・文字の大きさ・丸み）の変数と，入力欄などの土台
├── assets/fonts/           画面の文字（Zen Maru Gothic）．文字を絞ったファイルをアプリと一緒に配る
├── api/                    fetch の薄い層．400 は ValidationError として項目ごとに持つ
│                           tasks ・ workHours ・ fixedEvents ・ recurringEvents
├── functions/week.ts       週の計算（月曜はじまり・ローカル日付で組み立てる）と曜日の変換
├── functions/timeGrid.ts   時間軸の計算（時刻と高さの変換・重なる予定の横の割り当て）
├── components/Week/        DayColumn ・ TaskList ・ TimeGrid ・ EventBlock ・ 追加と詳細のフォーム
├── components/Settings/    SettingsPage ・ 稼働時間の編集 ・ 繰り返し予定の一覧と追加・編集
├── components/Common/      Button ・ Modal ・ Tabs ・ Snackbar ・ RepeatIcon ・ フォームの共通の見た目
└── contexts/               SnackbarProvider（通知を 1 か所で持ち useSnackbar() で出す）
```

画面は週と設定の 2 つだけなので，ルーティングのライブラリは入れず，`App` の state で切り替えている．

画面の文字は Zen Maru Gothic（SIL Open Font License 1.1）．収録する文字を絞り，数字の幅を揃えたファイルを置いている．
出どころと変えたことは `frontend/src/assets/fonts/README.md` に書いた．

## 動かし方

### DB を用意する（最初の 1 回）

PostgreSQL が `localhost:5432` で動いている前提．接続するユーザー名は `backend/src/main/resources/application.properties` の既定値か，環境変数 `SPRING_DATASOURCE_USERNAME` で決まる．

```
# 開発用．表は手で作る
createdb taskreflow
psql taskreflow -f backend/src/main/resources/schema.sql
psql taskreflow -f backend/src/main/resources/data.sql    # 開発用ユーザーを 1 人入れる

# テスト用．DB だけ作れば，表はテストの起動時に作られる
createdb taskreflow_test
```

`schema.sql` は先頭で `DROP TABLE` をするので，流すと**その DB のデータは全部消える**．スキーマを変えたときは，ローカルと本番（Neon）の両方に手で流す．

表を 1 つだけ作り直すときは，`schema.sql` をまるごと流さず，その表の `DROP TABLE` から `CREATE TABLE` の終わりまでを抜き出して流す．こうすると，ほかの表のデータは残る．

アプリは表を作らない（`spring.sql.init.mode=never`．always だと起動のたびにデータが消えるため）．テストだけは専用の DB（`taskreflow_test`）を指し，起動のたびに表を作り直す．

### 起動する

```
# backend
cd backend && ./gradlew bootRun            # localhost:8080

# frontend（/api を 8080 にプロキシする）
cd frontend && npm install && npm run dev  # localhost:5173
```

### テスト

```
cd backend && ./gradlew test               # taskreflow_test に繋ぐ．開発用の DB には触らない
```

### 本番と同じ構成を手元で試す

```
docker build -t task-reflow .
docker run --rm -p 8080:8080 \
  -e SPRING_DATASOURCE_URL='jdbc:postgresql://<host>/<db>?sslmode=require' \
  -e SPRING_DATASOURCE_USERNAME=... -e SPRING_DATASOURCE_PASSWORD=... \
  task-reflow
```

## これから

| Phase | やること |
|---|---|
| ~~B~~ | ~~曜日ごとの稼働時間・固定イベントの API と，時間軸グリッドへの表示~~（済） |
| **C** | **タスクの合間配置（reflow）と，入りきらない分の自動スライド** ── このアプリの核心 |
| **D** | ログインなどのユーザー機能（いまはユーザーが固定） |
