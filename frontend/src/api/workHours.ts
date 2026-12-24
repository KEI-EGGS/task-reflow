import { BASE, ValidationError } from './tasks'

/** user_work_hours テーブルの1行．バックエンドの WorkHours レコードと対応する */
export type WorkHours = {
  dayOfWeek: number // 0:日曜 〜 6:土曜
  startTime: string // "09:00"
  endTime: string // "18:00"
}

/** 設定済みの稼働時間を曜日順で取得する．未設定の曜日は含まれない */
export async function fetchWorkHours(): Promise<WorkHours[]> {
  const res = await fetch(`${BASE}/work-hours`)
  if (!res.ok) {
    throw new Error(`稼働時間の取得に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** 稼働時間の登録時に送る本文．曜日は URL のパスに入れるので含めない */
export type WorkHoursUpsertRequest = {
  startTime: string
  endTime: string
}

/** ある曜日の稼働時間を登録し，登録後の値を返す．既にあれば置き換える */
export async function putWorkHours(
  dayOfWeek: number,
  req: WorkHoursUpsertRequest,
): Promise<WorkHours> {
  const res = await fetch(`${BASE}/work-hours/${dayOfWeek}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  // 400 のときだけ本文が {項目名: メッセージ} なので，専用の例外に詰め替える
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`稼働時間の登録に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** ある曜日の稼働時間を解除し，未設定に戻す．成功しても本文は返らない（204） */
export async function deleteWorkHours(dayOfWeek: number): Promise<void> {
  const res = await fetch(`${BASE}/work-hours/${dayOfWeek}`, {
    method: 'DELETE',
  })
  if (!res.ok) {
    throw new Error(`稼働時間の解除に失敗しました（${res.status}）`)
  }
}
