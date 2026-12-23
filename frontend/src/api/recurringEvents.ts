import { BASE, ValidationError } from './tasks'

/** recurring_events テーブルの1行．毎週の予定の定義．バックエンドの RecurringEvent レコードと対応する */
export type RecurringEvent = {
  id: number
  userId: number
  title: string
  description: string | null
  dayOfWeek: number // 0:日曜 〜 6:土曜
  startTime: string // "13:00"
  endTime: string // "15:00"
  generatedUntil: string | null // "2026-10-18"．まだ予定を生成していなければ null
  createdAt: string
}

/** 繰り返しイベントの定義を，曜日・開始時刻の順で取得する */
export async function fetchRecurringEvents(): Promise<RecurringEvent[]> {
  const res = await fetch(`${BASE}/recurring-events`)
  if (!res.ok) {
    throw new Error(`繰り返しの予定の取得に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** 繰り返しイベントの作成時と更新時に送る本文．id・userId はサーバーが決めるので送らない */
export type RecurringEventRequest = {
  title: string
  description: string | null
  dayOfWeek: number
  startTime: string
  endTime: string
}

/**
 * 繰り返しイベントの定義を1件追加し，DB が確定させた値を含む定義を返す．
 * 各週の予定はここでは作られない．固定イベントを期間で取得したときに，サーバーが生成する．
 */
export async function createRecurringEvent(
  req: RecurringEventRequest,
): Promise<RecurringEvent> {
  const res = await fetch(`${BASE}/recurring-events`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  // 400 のときだけ本文が {項目名: メッセージ} なので，専用の例外に詰め替える
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`繰り返しの予定の追加に失敗しました（${res.status}）`)
  }
  return res.json()
}

/**
 * 繰り返しイベントの定義を1件，送った内容に書き換え，書き換えた後の定義を返す．
 * 今日以降の予定も新しい内容になる．今日より前の予定は変わらない．
 */
export async function updateRecurringEvent(
  id: number,
  req: RecurringEventRequest,
): Promise<RecurringEvent> {
  const res = await fetch(`${BASE}/recurring-events/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  // 400 のときだけ本文が {項目名: メッセージ} なので，専用の例外に詰め替える
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`繰り返しの予定の更新に失敗しました（${res.status}）`)
  }
  return res.json()
}

/**
 * 繰り返しイベントの定義を1件削除する．成功しても本文は返らない（204）．
 * 今日以降の予定も一緒に消える．今日より前の予定は，単発の予定として残る．
 */
export async function deleteRecurringEvent(id: number): Promise<void> {
  const res = await fetch(`${BASE}/recurring-events/${id}`, {
    method: 'DELETE',
  })
  if (!res.ok) {
    throw new Error(`繰り返しの予定の削除に失敗しました（${res.status}）`)
  }
}
