import { useState } from 'react'
import {
  ValidationError,
  type FieldErrors,
  type Task,
  type TaskRequest,
} from '../../api/tasks'
import Button from '../Common/Button'
import type { TaskFormValues } from './taskFormValues'
import '../Common/Form.css'

type Props = {
  /** 開いたときに入力欄へ入れておく値 */
  initial: TaskFormValues
  /** 保存の通信．追加か更新かは親が決めて渡す */
  save: (req: TaskRequest) => Promise<Task>
  /** 送信ボタンの文言．「追加」「保存」など */
  submitLabel: string
  /** 「削除」が押されたとき．渡されなければ，削除のボタンを出さない */
  onDelete?: () => void
  /** 保存に成功したとき．サーバーが返したタスクを渡す */
  onSaved: (task: Task) => void
  onCancel: () => void
}

/**
 * タスク1件の入力フォーム．追加にも編集にも使う．
 * 入力を集めて save を呼び，検証エラーを項目の下に出す．どの通信をするかは知らない
 */
function TaskForm({
  initial,
  save,
  submitLabel,
  onDelete,
  onSaved,
  onCancel,
}: Props) {
  const [title, setTitle] = useState(initial.title)
  const [minutes, setMinutes] = useState(initial.minutes)
  const [deadline, setDeadline] = useState(initial.deadline)
  const [description, setDescription] = useState(initial.description)
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setSaving(true)
    setFieldErrors({})
    setError(null)
    try {
      const saved = await save({
        title,
        minutes: Number(minutes),
        // 日付の欄は，未入力を空文字で返す．サーバーには「締め切りなし」として null を送る
        deadline: deadline === '' ? null : deadline,
        description: description === '' ? null : description,
      })
      onSaved(saved)
    } catch (e) {
      // 400 のときは閉じない．項目ごとのメッセージを出して直してもらう
      if (e instanceof ValidationError) {
        setFieldErrors(e.fields)
      } else {
        setError((e as Error).message)
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <form className="form" onSubmit={handleSubmit}>
      {error && <p className="error">{error}</p>}

      <label>
        タスク名
        <input
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          aria-invalid={Boolean(fieldErrors.title)}
          autoFocus
        />
        {fieldErrors.title && (
          <span className="error">{fieldErrors.title}</span>
        )}
      </label>

      <label>
        見積もり（分）
        <input
          type="number"
          value={minutes}
          onChange={(e) => setMinutes(e.target.value)}
          aria-invalid={Boolean(fieldErrors.minutes)}
        />
        {fieldErrors.minutes && (
          <span className="error">{fieldErrors.minutes}</span>
        )}
      </label>

      <label>
        締め切り（任意）
        <input
          type="date"
          value={deadline}
          onChange={(e) => setDeadline(e.target.value)}
          aria-invalid={Boolean(fieldErrors.deadline)}
        />
        {fieldErrors.deadline && (
          <span className="error">{fieldErrors.deadline}</span>
        )}
      </label>

      <label>
        補足（任意）
        <input
          value={description}
          onChange={(e) => setDescription(e.target.value)}
        />
      </label>

      <div className="form-actions">
        {onDelete && (
          <Button
            variant="danger"
            className="form-actions-delete"
            onClick={onDelete}
            disabled={saving}
          >
            削除
          </Button>
        )}
        <Button onClick={onCancel}>キャンセル</Button>
        <Button type="submit" variant="primary" disabled={saving}>
          {saving ? `${submitLabel}中…` : submitLabel}
        </Button>
      </div>
    </form>
  )
}

export default TaskForm
