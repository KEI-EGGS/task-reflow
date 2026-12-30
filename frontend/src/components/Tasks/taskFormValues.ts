import type { Task } from '../../api/tasks'

/**
 * タスクのフォームの入力欄の値．入力欄はどれも文字列で値を持つので，文字列のまま持つ．
 * 見積もりは送るときに数へ直し，締め切りと補足は未入力を空文字で持って，送るときに null へ直す
 */
export type TaskFormValues = {
  title: string
  minutes: string
  deadline: string
  description: string
}

/** 追加のフォームを開いたときの値．見積もりだけ，よく使う 60 分を入れておく */
export const EMPTY_TASK_FORM_VALUES: TaskFormValues = {
  title: '',
  minutes: '60',
  deadline: '',
  description: '',
}

/** いまあるタスクから，編集のフォームの初期値を作る */
export function toTaskFormValues(task: Task): TaskFormValues {
  return {
    title: task.title,
    minutes: String(task.minutes),
    deadline: task.deadline ?? '',
    description: task.description ?? '',
  }
}
