import { useEffect, useRef, useState } from 'react'
import { createTask, type Task } from './api/tasks'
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
import TaskForm from './components/Tasks/TaskForm'
import { EMPTY_TASK_FORM_VALUES } from './components/Tasks/taskFormValues'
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
import TaskListPage from './components/Tasks/TaskListPage'
import { useSnackbar } from './contexts/SnackbarProvider'
import './App.css'

/** 追加モーダルのタブ．何を追加するかを選ぶ */
type AddTab = 'task' | 'event'

/**
 * 日付を持つものを，日付ごとに振り分ける．
 * 日付の入っている項目名を決め打ちにしないよう，取り出し方を dateOf で受け取る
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
  // 出している画面．画面は3つだけなので，ルータを入れずに state で切り替える
  const [view, setView] = useState<'week' | 'tasks' | 'settings'>('week')
  // 表示している週の固定イベント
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
  const [tab, setTab] = useState<AddTab>('event')
  // 詳細を開いている予定．null のとき詳細は閉じている
  const [selected, setSelected] = useState<FixedEvent | null>(null)
  const snackbar = useSnackbar()

  const week = weekOf(anchor)
  const today = toISODate(now)
  const eventsByDate = groupByDate(events, (event) => event.date)
  // 今日がこの週に含まれていれば「今週へ」は出さない
  const isThisWeek = week.days.includes(today)

  useEffect(() => {
    // 週の画面でだけ使う．設定で足したり消したりした繰り返しの予定は，
    // 週の画面に戻ったときに取り直すと反映される
    if (view !== 'week') return
    // 週を素早く切り替えると取得が並走し，返る順番は保証されない．
    // この effect が最新かどうかを印として持ち，古い応答では state を触らない
    let current = true
    setEventsError(null)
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
    // 週の画面でだけ使う．設定で変えた内容は，週の画面に戻ったときに取り直す
    if (view !== 'week') return
    let current = true
    // 時間軸の上端に，稼働時間から決めた時刻が来るようにする．
    // 見出しは上に固定されていて，時間軸はちょうどその高さぶん下から始まる．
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
        // 取れなくても，帯が出ないだけで予定と時間軸は使える．エラーの文だけ出す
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
   * 追加モーダルを開く．最初のタブは予定にする．週の画面は予定を見る画面なので，ここで足すのも予定が主になる．
   * タスクは一覧の画面から足すのが主で，ここからも足せるようにタブを残している．
   * 前に開いたときのタブを引き継がないよう，開くたびに予定へ戻す
   */
  function openAddModal(placement: Placement) {
    setPlacement(placement)
    setTab('event')
  }

  /** 日付（yyyy-MM-dd）が，表示中の週に入っているか */
  function isInWeek(date: string): boolean {
    return date >= week.from && date <= week.to
  }

  /**
   * タスクの追加に成功したときの反映．週の画面にはタスクを出さないので，
   * 通知で知らせ，そのボタンから一覧へ移れるようにする
   */
  function handleTaskCreated(created: Task) {
    snackbar.show(`「${created.title}」を追加しました`, {
      label: '一覧を見る',
      onClick: () => setView('tasks'),
    })
    setPlacement(null)
  }

  /**
   * 予定の追加に成功したときの反映．表示中の週の内なら一覧に足し，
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

  /** 予定の削除に成功したときの反映．一覧から除いて詳細を閉じ，通知で知らせる */
  function handleEventDeleted(deleted: FixedEvent) {
    setEvents(events.filter((e) => e.id !== deleted.id))
    setSelected(null)
    snackbar.show(`「${deleted.title}」を削除しました`)
  }

  if (view === 'tasks') {
    return (
      <main>
        <TaskListPage today={today} onBack={() => setView('week')} />
      </main>
    )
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
        <Button onClick={() => setView('tasks')}>タスク一覧</Button>
        <Button onClick={() => setView('settings')}>設定</Button>
      </header>

      {eventsError && <p className="error">{eventsError}</p>}
      {workHoursError && <p className="error">{workHoursError}</p>}

      <div className="week-scroll" ref={scrollRef}>
        <div className="week">
          {/* 時刻の列．上の空きは，曜日の列の見出しに高さを合わせるためのもの */}
          <div className="axis-column">
            <div className="axis-head" />
            <TimeAxis />
          </div>
          {week.days.map((day, dayIndex) => (
            <DayColumn
              key={day}
              date={day}
              dayIndex={dayIndex}
              events={eventsByDate.get(day) ?? []}
              workHours={workHours.find(
                (h) => h.dayOfWeek === toDbDayOfWeek(dayIndex),
              )}
              nowMinutes={day === today ? minutesOfDay(now) : undefined}
              isToday={day === today}
              // 列の見出しを押したら，その日の予定を足すものとして開く
              onAdd={(date) => openAddModal({ date })}
              onSelectEvent={setSelected}
              // 時間軸の上で押されたら，その時刻から始まる予定を足すものとして開く
              onPickTime={(date, startTime) =>
                openAddModal({ date, startTime })
              }
            />
          ))}
        </div>
      </div>

      {placement && (
        <Modal title="追加" onClose={() => setPlacement(null)}>
          <Tabs
            tabs={[
              { key: 'event', label: '予定' },
              { key: 'task', label: 'タスク' },
            ]}
            selected={tab}
            onSelect={setTab}
          />
          {tab === 'event' ? (
            <EventForm
              initial={toEventFormValues(placement)}
              save={createFixedEvent}
              submitLabel="追加"
              onSaved={handleEventCreated}
              onCancel={() => setPlacement(null)}
            />
          ) : (
            <TaskForm
              initial={EMPTY_TASK_FORM_VALUES}
              save={createTask}
              submitLabel="追加"
              onSaved={handleTaskCreated}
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
