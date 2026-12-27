import { useState } from 'react'
import type { FixedEvent, FixedEventRequest } from '../../api/fixedEvents'
import { ValidationError, type FieldErrors } from '../../api/tasks'
import Button from '../Common/Button'
import '../Common/Form.css'

/** フォームの入力欄の値．説明は，未入力を空文字で持つ */
export type EventFormValues = {
  date: string
  startTime: string
  endTime: string
  title: string
  description: string
}

type Props = {
  /** 開いたときに入力欄へ入れておく値 */
  initial: EventFormValues
  /** 保存の通信．追加か更新かは親が決めて渡す */
  save: (req: FixedEventRequest) => Promise<FixedEvent>
  /** 送信ボタンの文言．「追加」「保存」など */
  submitLabel: string
  /** 入力欄の上に出す注意書き．無ければ出さない */
  note?: string
  /** 保存に成功したとき．サーバーが返した予定を渡す */
  onSaved: (event: FixedEvent) => void
  onCancel: () => void
}

/**
 * 予定1件の入力フォーム．追加にも編集にも使う．
 * 入力を集めて save を呼び，検証エラーを項目の下に出す．どの通信をするかは知らない
 */
function EventForm({
  initial,
  save,
  submitLabel,
  note,
  onSaved,
  onCancel,
}: Props) {
  // initial を見るのは最初の1回だけ．開いた後に親が描き直されても，入力中の値は変わらない
  const [date, setDate] = useState(initial.date)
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
        date,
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
        日付
        <input
          type="date"
          value={date}
          onChange={(e) => setDate(e.target.value)}
          aria-invalid={Boolean(fieldErrors.date)}
        />
        {fieldErrors.date && <span className="error">{fieldErrors.date}</span>}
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
        <Button onClick={onCancel}>キャンセル</Button>
        <Button type="submit" variant="primary" disabled={saving}>
          {saving ? `${submitLabel}中…` : submitLabel}
        </Button>
      </div>
    </form>
  )
}

export default EventForm
