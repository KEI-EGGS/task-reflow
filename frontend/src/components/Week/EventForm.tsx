import { useState } from 'react'
import {
  createFixedEvent,
  type FixedEvent,
} from '../../api/fixedEvents'
import { ValidationError, type FieldErrors } from '../../api/tasks'
import { DAY_MINUTES, formatHHmm, parseHHmm } from '../../functions/timeGrid'
import type { Placement } from './placement'
import '../Common/Form.css'
import './EventForm.css'

/** 置き場所に時刻が無いときの，開始時刻の初期値 */
const DEFAULT_START_TIME = '09:00'

/**
 * 終了時刻の初期値．開始の 60 分後にする．
 * 日をまたぐ予定は作れないので，24:00 以降になるときは 23:59 にする
 */
function defaultEndTime(startTime: string): string {
  const end = parseHHmm(startTime) + 60
  return end >= DAY_MINUTES ? '23:59' : formatHHmm(end)
}

type Props = {
  placement: Placement
  onCreated: (event: FixedEvent) => void
  onCancel: () => void
}

/** 単発の予定を1件追加するフォーム．置き場所を初期値として受け取る */
function EventForm({ placement, onCreated, onCancel }: Props) {
  const initialStart = placement.startTime ?? DEFAULT_START_TIME
  const [date, setDate] = useState(placement.date)
  const [startTime, setStartTime] = useState(initialStart)
  const [endTime, setEndTime] = useState(defaultEndTime(initialStart))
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
      const created = await createFixedEvent({
        title,
        description: description === '' ? null : description,
        date,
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
        日付
        <input
          type="date"
          value={date}
          onChange={(e) => setDate(e.target.value)}
        />
        {fieldErrors.date && <span className="error">{fieldErrors.date}</span>}
      </label>

      <div className="event-form-times">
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

export default EventForm
