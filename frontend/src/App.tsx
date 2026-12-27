import { useEffect, useRef, useState } from 'react'
import {
  deleteTask,
  fetchTasksInRange,
  updateTask,
  type Task,
} from './api/tasks'
import {
  createFixedEvent,
  fetchFixedEventsInRange,
  type FixedEvent,
} from './api/fixedEvents'
import { fetchWorkHours, type WorkHours } from './api/workHours'
import {
  initialScrollMinutes,
  minutesOfDay,
  minutesToPx,
} from './functions/timeGrid'
import {
  fromISODate,
  shiftDays,
  toDbDayOfWeek,
  toISODate,
  weekOf,
} from './functions/week'
import DayColumn from './components/Week/DayColumn'
import TimeAxis from './components/Week/TimeAxis'
import TaskForm from './components/Week/TaskForm'
import EventForm from './components/Week/EventForm'
import {
  toEventFormValues,
  type Placement,
} from './components/Week/placement'
import EventDetail from './components/Week/EventDetail'
import Modal from './components/Common/Modal'
import Button from './components/Common/Button'
import Logo from './components/Common/Logo'
import Tabs from './components/Common/Tabs'
import SettingsPage from './components/Settings/SettingsPage'
import { useSnackbar } from './contexts/SnackbarProvider'
import './App.css'

/** 追加モーダルのタブ．何を追加するかを選ぶ */
type AddTab = 'task' | 'event'

/**
 * タスクや予定を，日付ごとに振り分ける．
 * 日付の入っている項目名が種類によって違うので，取り出し方を dateOf で受け取る
 */
function groupByDate<T>(
  items: T[],
  dateOf: (item: T) => string,
): Map<string, T[]> {
  const byDate = new Map<string, T[]>()
  for (const item of items) {
    const date = dateOf(item)
    const sameDay = byDate.get(date)
    if (sameDay) {
      sameDay.push(item)
    } else {
      byDate.set(date, [item])
    }
  }
  return byDate
}

function App() {
  // 表示している週を代表する日．← → でこの日を ±7 日ずらす
  const [anchor, setAnchor] = useState(() => new Date())
  // 出している画面．画面は2つだけなので，ルータを入れずに state で切り替える
  const [view, setView] = useState<'week' | 'settings'>('week')
  const [tasks, setTasks] = useState<Task[]>([])
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  // 表示している週の固定イベント．タスクとは別に取るので，エラーも別に持つ
  const [events, setEvents] = useState<FixedEvent[]>([])
  const [eventsError, setEventsError] = useState<string | null>(null)
  // 曜日ごとの稼働時間．週を移動しても変わらないので，週の画面を出したときにだけ取る
  const [workHours, setWorkHours] = useState<WorkHours[]>([])
  const [workHoursError, setWorkHoursError] = useState<string | null>(null)
  // 縦横にスクロールする要素．開いたときの位置を合わせるために参照を持つ
  const scrollRef = useRef<HTMLDivElement>(null)
  // 現在の日時．現在時刻の線と「今日」の判定に使う．1分ごとに入れ替える
  const [now, setNow] = useState(() => new Date())
  // null のときモーダルは閉じている．開くときは「どこに置くか」を入れる
  const [placement, setPlacement] = useState<Placement | null>(null)
  // 追加モーダルで選ばれているタブ
  const [tab, setTab] = useState<AddTab>('task')
  // 詳細を開いている予定．null のとき詳細は閉じている
  const [selected, setSelected] = useState<FixedEvent | null>(null)
  const snackbar = useSnackbar()

  const week = weekOf(anchor)
  const today = toISODate(now)
  const tasksByDate = groupByDate(tasks, (task) => task.scheduledDate)
  const eventsByDate = groupByDate(events, (event) => event.date)
  // 今日がこの週に含まれていれば「今週へ」は出さない
  const isThisWeek = week.days.includes(today)

  useEffect(() => {
    // 設定画面では使わない．設定で足したり消したりした繰り返しの予定は，
    // 週の画面に戻ったときに取り直すと反映される
    if (view !== 'week') return
    // 週を素早く切り替えると取得が並走し，返る順番は保証されない．
    // この effect が最新かどうかを印として持ち，古い応答では state を触らない
    let current = true
    setLoading(true)
    setError(null)
    setEventsError(null)
    fetchTasksInRange(week.from, week.to)
      .then((fetched) => {
        if (current) setTasks(fetched)
      })
      .catch((e: Error) => {
        if (current) setError(e.message)
      })
      .finally(() => {
        if (current) setLoading(false)
      })
    // タスクとまとめて待たない．まとめると，片方の失敗でもう片方も表示できなくなる
    fetchFixedEventsInRange(week.from, week.to)
      .then((fetched) => {
        if (current) setEvents(fetched)
      })
      .catch((e: Error) => {
        if (current) setEventsError(e.message)
      })
    return () => {
      current = false
    }
    // week は毎回新しいオブジェクトになるので，中身の文字列を依存に使う．
    // view を入れるのは，設定から戻ったときにも走らせるため
  }, [week.from, week.to, view])

  useEffect(() => {
    // 設定画面では使わない．設定で変えた内容は，週の画面に戻ったときに取り直す
    if (view !== 'week') return
    let current = true
    // 時間軸の上端に，稼働時間から決めた時刻が来るようにする．
    // 見出しとタスク一覧は上に固定されていて，時間軸はちょうどその高さぶん下から始まる．
    // 2つが打ち消し合うので，スクロール量は「0:00 からその時刻までの高さ」だけでよい
    function scrollToStart(hours: WorkHours[]) {
      if (scrollRef.current) {
        scrollRef.current.scrollTop = minutesToPx(initialScrollMinutes(hours))
      }
    }
    fetchWorkHours()
      .then((fetched) => {
        if (!current) return
        setWorkHours(fetched)
        // 前の取得が失敗していた場合に，その文を消す
        setWorkHoursError(null)
        scrollToStart(fetched)
      })
      .catch((e: Error) => {
        if (!current) return
        // 取れなくても，帯が出ないだけでタスクと時間軸は使える．エラーの文だけ出す
        setWorkHoursError(e.message)
        // 稼働時間が無いときと同じ位置にする．0:00 のままだと，開くたびに深夜が出る
        scrollToStart([])
      })
    return () => {
      current = false
    }
  }, [view])

  useEffect(() => {
    // 線の位置は分までしか見ないので，1分ごとで足りる
    const timer = setInterval(() => setNow(new Date()), 60_000)
    return () => clearInterval(timer)
  }, [])

  /**
   * 追加モーダルを開く．最初のタブは，指定が無ければタスクにする．
   * 前に開いたときのタブを引き継がないよう，置き場所と一緒にここで決める
   */
  function openAddModal(placement: Placement, tab: AddTab = 'task') {
    setPlacement(placement)
    setTab(tab)
  }

  /** 日付（yyyy-MM-dd）が，表示中の週に入っているか */
  function isInWeek(date: string): boolean {
    return date >= week.from && date <= week.to
  }

  /**
   * タスクの追加に成功したときの反映．表示中の週の内ならその列に足し，
   * 外なら画面は動かさず，通知のボタンでその週へ移れるようにする
   */
  function handleTaskCreated(created: Task) {
    if (isInWeek(created.scheduledDate)) {
      setTasks([...tasks, created])
      snackbar.show(`${created.scheduledDate} に追加しました`)
    } else {
      snackbar.show(`${created.scheduledDate} に追加しました（表示中の週の外）`, {
        label: 'その週へ移動',
        onClick: () => setAnchor(fromISODate(created.scheduledDate)),
      })
    }
    setPlacement(null)
  }

  /**
   * 予定の追加に成功したときの反映．タスクのときと同じく，表示中の週の内なら一覧に足し，
   * 外なら画面は動かさず，通知のボタンでその週へ移れるようにする
   */
  function handleEventCreated(created: FixedEvent) {
    const when = `${created.date} ${created.startTime}`
    if (isInWeek(created.date)) {
      setEvents([...events, created])
      snackbar.show(`${when} に予定を追加しました`)
    } else {
      snackbar.show(`${when} に予定を追加しました（表示中の週の外）`, {
        label: 'その週へ移動',
        onClick: () => setAnchor(fromISODate(created.date)),
      })
    }
    setPlacement(null)
  }

  /**
   * 予定の更新に成功したときの反映．日付が表示中の週の内なら同じ id の予定を差し替え，
   * 外へ動いたなら一覧から外して，通知のボタンでその週へ移れるようにする
   */
  function handleEventUpdated(updated: FixedEvent) {
    if (isInWeek(updated.date)) {
      setEvents(events.map((e) => (e.id === updated.id ? updated : e)))
      snackbar.show(`「${updated.title}」を更新しました`)
    } else {
      setEvents(events.filter((e) => e.id !== updated.id))
      snackbar.show(`「${updated.title}」を更新しました（表示中の週の外）`, {
        label: 'その週へ移動',
        onClick: () => setAnchor(fromISODate(updated.date)),
      })
    }
    setSelected(null)
  }

  /** チェックの付け外し．todo ⇄ done を入れ替えて PUT する */
  async function toggleDone(task: Task) {
    try {
      const updated = await updateTask(task.id, {
        title: task.title,
        description: task.description,
        minutes: task.minutes,
        status: task.status === 'done' ? 'todo' : 'done',
      })
      setTasks(tasks.map((t) => (t.id === updated.id ? updated : t)))
    } catch (e) {
      setError((e as Error).message)
    }
  }

  /** タスクの × が押されたとき．確認してから削除し，通ったら一覧から外す */
  async function removeTask(task: Task) {
    if (!window.confirm(`「${task.title}」を削除しますか？`)) return
    try {
      await deleteTask(task.id)
      setTasks(tasks.filter((t) => t.id !== task.id))
    } catch (e) {
      setError((e as Error).message)
    }
  }

  /** 予定の削除に成功したときの反映．一覧から除いて詳細を閉じ，通知で知らせる */
  function handleEventDeleted(deleted: FixedEvent) {
    setEvents(events.filter((e) => e.id !== deleted.id))
    setSelected(null)
    snackbar.show(`「${deleted.title}」を削除しました`)
  }

  if (view === 'settings') {
    return (
      <main>
        <SettingsPage onBack={() => setView('week')} />
      </main>
    )
  }

  return (
    <main>
      <header className="week-nav">
        <Logo />
        <Button onClick={() => setAnchor(shiftDays(anchor, -7))}>←</Button>
        <h1>
          {week.from} 〜 {week.to}
        </h1>
        <Button onClick={() => setAnchor(shiftDays(anchor, 7))}>→</Button>
        {!isThisWeek && (
          <Button onClick={() => setAnchor(new Date())}>今週へ</Button>
        )}
        <Button variant="primary" onClick={() => openAddModal({ date: today })}>
          ＋ 追加
        </Button>
        <Button onClick={() => setView('settings')}>設定</Button>
      </header>

      {loading && <p>読み込み中…</p>}
      {error && <p className="error">{error}</p>}
      {eventsError && <p className="error">{eventsError}</p>}
      {workHoursError && <p className="error">{workHoursError}</p>}

      <div className="week-scroll" ref={scrollRef}>
        <div className="week">
          {/* 時刻の列．上の2つは，曜日の列の見出しとタスク一覧の行に高さを合わせるための空き */}
          <div className="axis-column">
            <div className="axis-head" />
            <div className="axis-tasks" />
            <TimeAxis />
          </div>
          {week.days.map((day, dayIndex) => (
            <DayColumn
              key={day}
              date={day}
              dayIndex={dayIndex}
              tasks={tasksByDate.get(day) ?? []}
              events={eventsByDate.get(day) ?? []}
              workHours={workHours.find(
                (h) => h.dayOfWeek === toDbDayOfWeek(dayIndex),
              )}
              nowMinutes={day === today ? minutesOfDay(now) : undefined}
              isToday={day === today}
              onToggleDone={toggleDone}
              onRemove={removeTask}
              onAdd={(date) => openAddModal({ date })}
              onSelectEvent={setSelected}
              // 時間軸の上で押されたら，その時刻から始まる予定を足すものとして開く
              onPickTime={(date, startTime) =>
                openAddModal({ date, startTime }, 'event')
              }
            />
          ))}
        </div>
      </div>

      {placement && (
        <Modal title="追加" onClose={() => setPlacement(null)}>
          <Tabs
            tabs={[
              { key: 'task', label: 'タスク' },
              { key: 'event', label: '予定' },
            ]}
            selected={tab}
            onSelect={setTab}
          />
          {tab === 'task' ? (
            <TaskForm
              placement={placement}
              onCreated={handleTaskCreated}
              onCancel={() => setPlacement(null)}
            />
          ) : (
            <EventForm
              initial={toEventFormValues(placement)}
              save={createFixedEvent}
              submitLabel="追加"
              onSaved={handleEventCreated}
              onCancel={() => setPlacement(null)}
            />
          )}
        </Modal>
      )}

      {selected && (
        <Modal title={selected.title} onClose={() => setSelected(null)}>
          <EventDetail
            event={selected}
            onUpdated={handleEventUpdated}
            onDeleted={handleEventDeleted}
          />
        </Modal>
      )}
    </main>
  )
}

export default App
