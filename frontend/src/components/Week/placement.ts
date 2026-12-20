/**
 * 追加モーダルを開くときに渡す「どこに置くか」．フォームの初期値になる．
 * startTime は予定のフォームだけが使う．時間軸の上で開いたときに入る
 */
export type Placement = { date: string; startTime?: string }
