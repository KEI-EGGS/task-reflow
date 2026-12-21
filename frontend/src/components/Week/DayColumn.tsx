import type { FixedEvent } from '../../api/fixedEvents'
import type { Task } from '../../api/tasks'
import type { WorkHours } from '../../api/workHours'
import TaskList from './TaskList'
import TimeGrid from './TimeGrid'
import './DayColumn.css'

/** 列の見出しに出す曜日．週は月曜はじまりで固定する */
const WEEKDAY_LABELS = ['月', '火', '水', '木', '金', '土', '日']

/** "2026-10-19" → "10/19" */
function toMonthDay(isoDate: string): string {
  const [, month, day] = isoDate.split('-')
  return `${Number(month)}/${Number(day)}`
}

type Props = {
  /** この列の日付．yyyy-MM-dd */
  date: string
  /** 月曜からの位置．曜日の見出しを引くのに使う */
  dayIndex: number
  /** この日のタスク．position 順で渡される */
  tasks: Task[]
  /** この日の固定イベント */
  events: FixedEvent[]
  /** この曜日の稼働時間．未設定の曜日なら undefined */
  workHours: WorkHours | undefined
  /** 現在時刻（0:00 からの分）．今日の列にだけ渡され，それ以外は undefined */
  nowMinutes: number | undefined
  isToday: boolean
  onToggleDone: (task: Task) => void
  onRemove: (task: Task) => void
  /** 見出しか，タスク一覧の空き領域がクリックされたとき．この列の日付を渡す */
  onAdd: (date: string) => void
  /** 予定のブロックが押されたとき */
  onSelectEvent: (event: FixedEvent) => void
  /** 時間軸の空いている所が押されたとき．この列の日付と，押された位置の時刻（HH:mm）を渡す */
  onPickTime: (date: string, startTime: string) => void
}

/** 週表示の1列．上から，曜日の見出し・その日のタスクの一覧・時間軸を持つ */
function DayColumn({
  date,
  dayIndex,
  tasks,
  events,
  workHours,
  nowMinutes,
  isToday,
  onToggleDone,
  onRemove,
  onAdd,
  onSelectEvent,
  onPickTime,
}: Props) {
  return (
    <section className={isToday ? 'day today' : 'day'}>
      <header onClick={() => onAdd(date)}>
        <span className="weekday">{WEEKDAY_LABELS[dayIndex]}</span>
        <span className="date">{toMonthDay(date)}</span>
      </header>

      <div className="day-tasks" onClick={() => onAdd(date)}>
        <TaskList
          tasks={tasks}
          onToggleDone={onToggleDone}
          onRemove={onRemove}
        />
      </div>

      <TimeGrid
        events={events}
        workHours={workHours}
        nowMinutes={nowMinutes}
        onSelectEvent={onSelectEvent}
        onPickTime={(startTime) => onPickTime(date, startTime)}
      />
    </section>
  )
}

export default DayColumn
