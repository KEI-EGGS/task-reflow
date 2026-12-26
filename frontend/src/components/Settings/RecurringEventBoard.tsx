import { useEffect, useState } from 'react'
import {
  createRecurringEvent,
  deleteRecurringEvent,
  fetchRecurringEvents,
  updateRecurringEvent,
  type RecurringEvent,
} from '../../api/recurringEvents'
import { useSnackbar } from '../../contexts/SnackbarProvider'
import {
  WEEKDAY_LABELS,
  fromDbDayOfWeek,
  toDbDayOfWeek,
} from '../../functions/week'
import Button from '../Common/Button'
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

/** 定義を，編集のフォームを開いたときの初期値に直す */
function toFormValues(event: RecurringEvent): RecurringEventFormValues {
  return {
    // 定義の曜日は 0:日曜 〜 6:土曜．フォームは画面上の順番で持つので直す
    dayIndex: fromDbDayOfWeek(event.dayOfWeek),
    startTime: event.startTime,
    endTime: event.endTime,
    title: event.title,
    // 説明なしは null で届く．入力欄は文字列しか持てないので，空文字にする
    description: event.description ?? '',
  }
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
  // 編集のモーダルで開いている定義．閉じている間は null
  const [editing, setEditing] = useState<RecurringEvent | null>(null)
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

  /** 更新に成功したときの反映．同じ id の定義を差し替えてモーダルを閉じ，通知で知らせる */
  function handleUpdated(updated: RecurringEvent) {
    // 取得が済むまではカードが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!events) return
    setEvents(events.map((e) => (e.id === updated.id ? updated : e)))
    setEditing(null)
    snackbar.show(`「${updated.title}」を更新しました`)
  }

  /**
   * 編集のモーダルで「削除」が押されたとき．確認してから削除し，通ったら一覧から外す．
   * 通っても失敗しても，モーダルは閉じる
   */
  async function handleDelete(event: RecurringEvent) {
    // 取得が済むまではカードが出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!events) return
    const ok = window.confirm(
      `「${event.title}」の今日以降の予定が消えます（過去の分は残ります）．削除しますか？`,
    )
    if (!ok) return
    setDeleteError(null)
    // 失敗のメッセージは7列の上に出る．モーダルを開いたままだと，その下に隠れて読めない
    setEditing(null)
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
        <Button variant="primary" onClick={() => setAdding(true)}>
          ＋ 追加
        </Button>
      </div>
      <div className="recurring-event-board">
        {WEEKDAY_LABELS.map((label, dayIndex) => (
          <div key={label} className="recurring-event-board-day">
            <span className="recurring-event-board-label">{label}</span>
            {eventsOfDay(events, dayIndex).map((event) => (
              <RecurringEventCard
                key={event.id}
                event={event}
                onSelect={setEditing}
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

      {editing && (
        <Modal title="繰り返し予定を編集" onClose={() => setEditing(null)}>
          <RecurringEventForm
            initial={toFormValues(editing)}
            save={(req) => updateRecurringEvent(editing.id, req)}
            submitLabel="保存"
            note="今日以降の予定が変わります．過去の予定は変わりません．"
            onDelete={() => handleDelete(editing)}
            onSaved={handleUpdated}
            onCancel={() => setEditing(null)}
          />
        </Modal>
      )}
    </>
  )
}

export default RecurringEventBoard
