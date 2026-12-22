import { useState } from 'react'
import {
  createRecurringEvent,
  type RecurringEvent,
} from '../../api/recurringEvents'
import { ValidationError, type FieldErrors } from '../../api/tasks'
import { WEEKDAY_LABELS, toDbDayOfWeek } from '../../functions/week'
import '../Common/Form.css'

type Props = {
  onCreated: (event: RecurringEvent) => void
  onCancel: () => void
}

/** 毎週の予定を1件追加するフォーム */
function RecurringEventForm({ onCreated, onCancel }: Props) {
  // 曜日は画面上の順番（0:月曜 〜 6:日曜）で持ち，送るときにサーバーの番号へ直す
  const [dayIndex, setDayIndex] = useState(0)
  const [startTime, setStartTime] = useState('09:00')
  const [endTime, setEndTime] = useState('10:00')
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [error, setError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setSaving(true)
    setFieldErrors({})
    setError(null)
    try {
      const created = await createRecurringEvent({
        title,
        description: description === '' ? null : description,
        dayOfWeek: toDbDayOfWeek(dayIndex),
        startTime,
        endTime,
      })
      onCreated(created)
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
        曜日
        <select
          value={dayIndex}
          // select の値は文字列で届くので，数に直してから持つ
          onChange={(e) => setDayIndex(Number(e.target.value))}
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
          />
          {fieldErrors.endTime && (
            <span className="error">{fieldErrors.endTime}</span>
          )}
        </label>
      </div>

      <label>
        予定名
        <input value={title} onChange={(e) => setTitle(e.target.value)} autoFocus />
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
        <button type="button" onClick={onCancel}>
          キャンセル
        </button>
        <button type="submit" disabled={saving}>
          {saving ? '追加中…' : '追加'}
        </button>
      </div>
    </form>
  )
}

export default RecurringEventForm
