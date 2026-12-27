import { useState } from 'react'
import type {
  RecurringEvent,
  RecurringEventRequest,
} from '../../api/recurringEvents'
import { ValidationError, type FieldErrors } from '../../api/tasks'
import { WEEKDAY_LABELS, toDbDayOfWeek } from '../../functions/week'
import Button from '../Common/Button'
import '../Common/Form.css'

/** フォームの入力欄の値．曜日は画面上の順番（0:月曜 〜 6:日曜），説明は未入力を空文字で持つ */
export type RecurringEventFormValues = {
  dayIndex: number
  startTime: string
  endTime: string
  title: string
  description: string
}

type Props = {
  /** 開いたときに入力欄へ入れておく値 */
  initial: RecurringEventFormValues
  /** 保存の通信．追加か更新かは親が決めて渡す */
  save: (req: RecurringEventRequest) => Promise<RecurringEvent>
  /** 送信ボタンの文言．「追加」「保存」など */
  submitLabel: string
  /** 入力欄の上に出す注意書き．無ければ出さない */
  note?: string
  /** 「削除」が押されたとき．渡されなければ，削除のボタンを出さない */
  onDelete?: () => void
  /** 保存に成功したとき．サーバーが返した定義を渡す */
  onSaved: (event: RecurringEvent) => void
  onCancel: () => void
}

/**
 * 毎週の予定1件の入力フォーム．追加にも編集にも使う．
 * 入力を集めて save を呼び，検証エラーを項目の下に出す．どの通信をするかは知らない
 */
function RecurringEventForm({
  initial,
  save,
  submitLabel,
  note,
  onDelete,
  onSaved,
  onCancel,
}: Props) {
  // 曜日は画面上の順番（0:月曜 〜 6:日曜）で持ち，送るときにサーバーの番号へ直す
  const [dayIndex, setDayIndex] = useState(initial.dayIndex)
  const [startTime, setStartTime] = useState(initial.startTime)
  const [endTime, setEndTime] = useState(initial.endTime)
  const [title, setTitle] = useState(initial.title)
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
        description: description === '' ? null : description,
        dayOfWeek: toDbDayOfWeek(dayIndex),
        startTime,
        endTime,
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
      {note && <p className="form-note">{note}</p>}

      <label>
        曜日
        <select
          value={dayIndex}
          // select の値は文字列で届くので，数に直してから持つ
          onChange={(e) => setDayIndex(Number(e.target.value))}
          aria-invalid={Boolean(fieldErrors.dayOfWeek)}
        >
          {WEEKDAY_LABELS.map((label, i) => (
            <option key={label} value={i}>
              {label}曜
            </option>
          ))}
        </select>
        {fieldErrors.dayOfWeek && (
          <span className="error">{fieldErrors.dayOfWeek}</span>
        )}
      </label>

      <div className="form-row">
        <label>
          開始
          <input
            type="time"
            value={startTime}
            onChange={(e) => setStartTime(e.target.value)}
            aria-invalid={Boolean(fieldErrors.startTime)}
          />
          {fieldErrors.startTime && (
            <span className="error">{fieldErrors.startTime}</span>
          )}
        </label>
        <label>
          終了
          <input
            type="time"
            value={endTime}
            onChange={(e) => setEndTime(e.target.value)}
            aria-invalid={Boolean(fieldErrors.endTime)}
          />
          {fieldErrors.endTime && (
            <span className="error">{fieldErrors.endTime}</span>
          )}
        </label>
      </div>

      <label>
        予定名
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
        説明（任意）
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

export default RecurringEventForm
