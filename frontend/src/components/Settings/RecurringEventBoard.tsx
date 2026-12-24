import { useEffect, useState } from 'react'
import {
  createRecurringEvent,
  deleteRecurringEvent,
  fetchRecurringEvents,
  type RecurringEvent,
} from '../../api/recurringEvents'
import { useSnackbar } from '../../contexts/SnackbarProvider'
import { WEEKDAY_LABELS, toDbDayOfWeek } from '../../functions/week'
import Modal from '../Common/Modal'
import RecurringEventCard from './RecurringEventCard'
import RecurringEventForm, {
  type RecurringEventFormValues,
} from './RecurringEventForm'
import './RecurringEventBoard.css'

/** 追加のフォームを開いたときの初期値．月曜の 9:00〜10:00 で，名前と説明は空 */
const NEW_EVENT_VALUES: RecurringEventFormValues = {
  dayIndex: 0,
  startTime: '09:00',
  endTime: '10:00',
  title: '',
  description: '',
}

/** ある曜日（画面上の順番．0:月曜 〜 6:日曜）の予定を，開始時刻の早い順で返す */
function eventsOfDay(
  events: RecurringEvent[],
  dayIndex: number,
): RecurringEvent[] {
  return (
    events
      .filter((event) => event.dayOfWeek === toDbDayOfWeek(dayIndex))
      // 時刻は "09:00" の形なので，文字列として比べれば時刻の順になる
      .sort((a, b) => a.startTime.localeCompare(b.startTime))
  )
}

/** 毎週の予定を，週の画面と同じ並びの7列で出す．各列に，その曜日の予定のカードを積む */
function RecurringEventBoard() {
  // 毎週の予定の定義．取得が済むまでは null
  const [events, setEvents] = useState<RecurringEvent[] | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  // 削除に失敗したときのメッセージ．7列の上に出す
  const [deleteError, setDeleteError] = useState<string | null>(null)
  // 追加のモーダルを開いているか
  const [adding, setAdding] = useState(false)
  const snackbar = useSnackbar()

  useEffect(() => {
    let current = true
    fetchRecurringEvents()
      .then((fetched) => {
        if (current) setEvents(fetched)
      })
      .catch((e: Error) => {
        if (current) setLoadError(e.message)
      })
    return () => {
      current = false
    }
  }, [])

  /** 追加に成功したときの反映．一覧に足してモーダルを閉じ，通知で知らせる */
  function handleCreated(created: RecurringEvent) {
    // 取得が済むまでは追加のボタンが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!events) return
    setEvents([...events, created])
    setAdding(false)
    snackbar.show(`「${created.title}」を追加しました`)
  }

  /** カードの × が押されたとき．確認してから削除し，通ったら一覧から外す */
  async function handleDelete(event: RecurringEvent) {
    // 取得が済むまではカードが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!events) return
    const ok = window.confirm(
      `「${event.title}」の今日以降の予定が消えます（過去の分は残ります）．削除しますか？`,
    )
    if (!ok) return
    setDeleteError(null)
    try {
      await deleteRecurringEvent(event.id)
      setEvents(events.filter((e) => e.id !== event.id))
      snackbar.show(`「${event.title}」を削除しました`)
    } catch (e) {
      setDeleteError((e as Error).message)
    }
  }

  if (loadError) return <p className="error">{loadError}</p>
  if (!events) return <p>読み込み中…</p>

  return (
    <>
      {deleteError && <p className="error">{deleteError}</p>}
      <div className="recurring-event-board-actions">
        <button onClick={() => setAdding(true)}>＋ 追加</button>
      </div>
      <div className="recurring-event-board">
        {WEEKDAY_LABELS.map((label, dayIndex) => (
          <div key={label} className="recurring-event-board-day">
            <span className="recurring-event-board-label">{label}</span>
            {eventsOfDay(events, dayIndex).map((event) => (
              <RecurringEventCard
                key={event.id}
                event={event}
                onDelete={handleDelete}
              />
            ))}
          </div>
        ))}
      </div>

      {adding && (
        <Modal title="繰り返し予定を追加" onClose={() => setAdding(false)}>
          <RecurringEventForm
            initial={NEW_EVENT_VALUES}
            save={createRecurringEvent}
            submitLabel="追加"
            onSaved={handleCreated}
            onCancel={() => setAdding(false)}
          />
        </Modal>
      )}
    </>
  )
}

export default RecurringEventBoard
