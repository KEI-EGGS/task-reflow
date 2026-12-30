# task-reflow

週のタスクを「時間の上に置く」ためのタスク管理アプリ．
ToDo リストと違い，稼働時間と固定イベントの **合間にタスクを流し込む（reflow）** ことを目標にしている．

**公開 URL：** https://task-reflow.onrender.com
（無料プランのため，しばらくアクセスが無いと停止する．最初の表示に 45 秒ほどかかる）

![週の画面．7 列の時間軸に，稼働時間の帯と予定が並ぶ](readme-images/week.png)

（画像はどれも見本のデータ）

## いまできること

### 週の画面

- 月曜はじまりの 7 列で今週を出す．各列は 0:00〜24:00 の時間軸
- ← → で前後の週へ移る．「今週へ」で戻る．今日は日付がオレンジの丸で囲まれ，現在時刻に青い線が出る
- 時間軸には，稼働時間を明るい帯で，予定をブロックで出す．時間の重なる予定は横に並ぶ
- 予定は黄緑で出す．毎週の予定から作られた予定には，印（↻）と左端の帯が付く
- 開いたときは，稼働時間の始まる少し前までスクロールした状態になる

### タスク

- タスクは，名前・見積もり（分）・締め切り・補足を持つ．締め切りは日付だけで，無しでもよい．やる日は持たない
- タスク一覧の「＋ 追加」から，モーダルで追加する．週の画面の追加モーダルの「タスク」タブからも足せる
- タスク一覧は「未完了」と「完了済み」のタブに分かれる
- 未完了は締め切りの早い順に並ぶ．締め切りなしは最後．締め切りを過ぎたものには「超過」の印が付く
- 行を押すと編集と削除ができる．削除は確認してから消す
- チェックを入れると完了になる．通知の「元に戻す」か，完了済みのチェックを外すと，未完了に戻る
- 完了済みは，完了にした月ごとに新しい順で出す．タブを初めて開いたときに 30 件を取り，「さらに前を読み込む」で続きを取る
- タスクはまだ時間軸には置かない（時間軸への配置は Phase C の続き）

![タスクの一覧．「未完了」のタブに，締め切りの早い順でタスクが並ぶ](readme-images/tasks.png)

### 予定

- 単発の予定は，追加モーダルの「予定」タブか，列の見出しか，時間軸の空いている所を押して追加する．時間軸では，押した位置の時刻（30 分単位）が開始に入る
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
GET    /api/tasks                    未完了のタスクの一覧
GET    /api/tasks/completed          完了済みを新しい順に 30 件．before= でそれより前を取る．続きがあるかも返す
POST   /api/tasks                    追加（Bean Validation．項目ごとのエラーを返す）
PUT    /api/tasks/{id}               更新．完了かどうかは変えない
DELETE /api/tasks/{id}               削除
PUT    /api/tasks/{id}/completion    完了にする．すでに完了なら，完了にした日時を変えない
DELETE /api/tasks/{id}/completion    未完了に戻す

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
├── functions/taskList.ts   タスクの一覧の計算（締め切りの順・月ごとの分け方・日付の表示）
├── components/Week/        DayColumn ・ TimeGrid ・ EventBlock ・ 予定の追加と詳細のフォーム
├── components/Tasks/       TaskListPage ・ TaskRow ・ CompletedMonth ・ タスクのフォーム
├── components/Settings/    SettingsPage ・ 稼働時間の編集 ・ 繰り返し予定の一覧と追加・編集
├── components/Common/      Button ・ Modal ・ Tabs ・ Snackbar ・ RepeatIcon ・ フォームの共通の見た目
└── contexts/               SnackbarProvider（通知を 1 か所で持ち useSnackbar() で出す）
```

画面は週・タスク一覧・設定の 3 つだけなので，ルーティングのライブラリは入れず，`App` の state で切り替えている．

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
| **C** | **タスクの合間配置（reflow）** ── このアプリの核心．締め切りを持つタスクと一覧の画面は済．残りは，空き時間へ置く計算と時間軸への表示，進み具合の報告と置き直し |
| **D** | ログインなどのユーザー機能（いまはユーザーが固定） |
