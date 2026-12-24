import { BASE, ValidationError } from './tasks'

/** fixed_events テーブルの1行．特定の日時に置かれた，動かせない予定．バックエンドの FixedEvent レコードと対応する */
export type FixedEvent = {
  id: number
  userId: number
  title: string
  description: string | null
  recurringEventId: number | null // 繰り返しの定義から生成された予定ならその ID．単発なら null
  date: string // "2026-10-18"
  startTime: string // "13:00"
  endTime: string // "15:00"
  createdAt: string
}

/**
 * 指定した期間の固定イベントを，日付・開始時刻の順で取得する．
 * from と to は両端を含む．単発の予定と，繰り返しから生成された予定の両方が返る．
 */
export async function fetchFixedEventsInRange(
  from: string,
  to: string,
): Promise<FixedEvent[]> {
  const res = await fetch(`${BASE}/fixed-events?from=${from}&to=${to}`)
  if (!res.ok) {
    throw new Error(`予定の取得に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** 単発の固定イベントの作成時と更新時に送る本文．id・userId はサーバーが決めるので送らない */
export type FixedEventRequest = {
  title: string
  description: string | null
  date: string
  startTime: string
  endTime: string
}

/** 単発の固定イベントを1件追加し，DB が確定させた値を含む予定を返す */
export async function createFixedEvent(
  req: FixedEventRequest,
): Promise<FixedEvent> {
  const res = await fetch(`${BASE}/fixed-events`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  // 400 のときだけ本文が {項目名: メッセージ} なので，専用の例外に詰め替える
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`予定の追加に失敗しました（${res.status}）`)
  }
  return res.json()
}

/**
 * 固定イベントを1件，送った内容に書き換え，書き換えた後の予定を返す．
 * 繰り返しから生成された予定を指定すると，その日の1件だけが変わり，
 * 繰り返しとの繋がりが外れる（返る予定の recurringEventId は null）．
 */
export async function updateFixedEvent(
  id: number,
  req: FixedEventRequest,
): Promise<FixedEvent> {
  const res = await fetch(`${BASE}/fixed-events/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  // 400 のときだけ本文が {項目名: メッセージ} なので，専用の例外に詰め替える
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`予定の更新に失敗しました（${res.status}）`)
  }
  return res.json()
}

/**
 * 固定イベントを1件削除する．成功しても本文は返らない（204）．
 * 繰り返しから生成された予定を指定しても，その日の1件だけが消える（定義と他の週の予定は残る）．
 */
export async function deleteFixedEvent(id: number): Promise<void> {
  const res = await fetch(`${BASE}/fixed-events/${id}`, { method: 'DELETE' })
  if (!res.ok) {
    throw new Error(`予定の削除に失敗しました（${res.status}）`)
  }
}
