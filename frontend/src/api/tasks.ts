// バックエンドの URL．開発中は Vite のプロキシ経由なので同一オリジンとして書ける
export const BASE = '/api'

/** tasks テーブルの1行．バックエンドの Task レコードと対応する */
export type Task = {
  id: number
  userId: number
  title: string
  description: string | null
  minutes: number
  /** 締め切り．"2026-10-18"．締め切りなしなら null */
  deadline: string | null
  /** 完了にした日時．"2026-10-12T05:30:00.123456Z"．未完了なら null */
  completedAt: string | null
  createdAt: string
}

/** 未完了のタスクをすべて取得する．並びは登録順で，締め切りの順には並んでいない */
export async function fetchIncompleteTasks(): Promise<Task[]> {
  const res = await fetch(`${BASE}/tasks`)
  if (!res.ok) {
    throw new Error(`タスクの取得に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** 完了済みのタスク．completedAt に必ず日時が入っている */
export type CompletedTask = Task & { completedAt: string }

/** 完了済みのタスクの，1 回ぶんの返事 */
export type CompletedTasksPage = {
  /** 完了にした日時の新しい順 */
  tasks: CompletedTask[]
  /** これより前に完了にしたタスクが，まだあるか */
  hasMore: boolean
}

/**
 * 完了済みのタスクを，完了にした日時の新しい順に 1 回ぶん取得する．
 * 続きを取るときは，前の返事の中でいちばん古い completedAt を before に渡す．
 * before には，サーバーが返した文字列をそのまま渡す．Date に直すと秒の下が 3 桁に切られ，
 * 境目がずれて，同じ瞬間に完了にしたタスクを取りこぼす
 */
export async function fetchCompletedTasks(
  before?: string,
): Promise<CompletedTasksPage> {
  // 日時の文字列には URL で意味を持つ記号（+ や :）が入るので，組み立てを URLSearchParams に任せる
  const query = before ? `?${new URLSearchParams({ before })}` : ''
  const res = await fetch(`${BASE}/tasks/completed${query}`)
  if (!res.ok) {
    throw new Error(`完了済みのタスクの取得に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** タスクの作成時と更新時に送る本文．id・userId はサーバーが決めるので送らない */
export type TaskRequest = {
  title: string
  description: string | null
  minutes: number
  deadline: string | null
}

/** 項目名 → エラーメッセージ．バックエンドが 400 で返す形 */
export type FieldErrors = Record<string, string>

/** 検証に失敗したことを，項目ごとのメッセージ付きで伝える例外 */
export class ValidationError extends Error {
  readonly fields: FieldErrors

  constructor(fields: FieldErrors) {
    super('入力内容を確認してください')
    this.fields = fields
  }
}

/** タスクを1件追加し，DB が確定させた値を含むタスクを返す */
export async function createTask(req: TaskRequest): Promise<Task> {
  const res = await fetch(`${BASE}/tasks`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  // 400 のときだけ本文が {項目名: メッセージ} なので，専用の例外に詰め替える
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`タスクの追加に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** タスクの内容を1件書き換え，書き換えた後のタスクを返す．完了かどうかは変えない */
export async function updateTask(
  id: number,
  req: TaskRequest,
): Promise<Task> {
  const res = await fetch(`${BASE}/tasks/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(req),
  })
  if (res.status === 400) {
    throw new ValidationError(await res.json())
  }
  if (!res.ok) {
    throw new Error(`タスクの更新に失敗しました（${res.status}）`)
  }
  return res.json()
}

/** タスクを1件削除する．成功しても本文は返らない（204） */
export async function deleteTask(id: number): Promise<void> {
  const res = await fetch(`${BASE}/tasks/${id}`, { method: 'DELETE' })
  if (!res.ok) {
    throw new Error(`タスクの削除に失敗しました（${res.status}）`)
  }
}

/** タスクを完了にし，完了にした後のタスクを返す．完了にした日時はサーバーが入れる */
export async function completeTask(id: number): Promise<CompletedTask> {
  const res = await fetch(`${BASE}/tasks/${id}/completion`, { method: 'PUT' })
  if (!res.ok) {
    throw new Error(`タスクを完了にできませんでした（${res.status}）`)
  }
  return res.json()
}

/** タスクを未完了に戻し，戻した後のタスクを返す */
export async function uncompleteTask(id: number): Promise<Task> {
  const res = await fetch(`${BASE}/tasks/${id}/completion`, {
    method: 'DELETE',
  })
  if (!res.ok) {
    throw new Error(`タスクを未完了に戻せませんでした（${res.status}）`)
  }
  return res.json()
}
