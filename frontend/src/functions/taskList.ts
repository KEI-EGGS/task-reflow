import type { CompletedTask, Task } from '../api/tasks'
import {
  WEEKDAY_LABELS,
  fromDbDayOfWeek,
  fromISODate,
  toISODate,
} from './week'

/**
 * 未完了のタスクを，一覧に出す順に並べる．
 * 締め切りの早い順．締め切りなしは最後．同じなら登録の古い順．
 * 渡された配列は書き換えず，並べ直した新しい配列を返す．
 * 画面は追加や編集のあとに手元の配列を差し替えるだけなので，並べ方をここ 1 か所に置く
 */
export function sortIncompleteTasks(tasks: Task[]): Task[] {
  return [...tasks].sort((a, b) => {
    if (a.deadline !== b.deadline) {
      // 締め切りなしは，締め切りのあるものより後ろ
      if (a.deadline === null) return 1
      if (b.deadline === null) return -1
      // yyyy-MM-dd は，文字列として比べた順が日付の順と一致する
      return a.deadline < b.deadline ? -1 : 1
    }
    // id は登録のたびに増えるので，小さいほうが先に登録したもの
    return a.id - b.id
  })
}

/**
 * 締め切りを過ぎているか．今日が締め切りの日のうちは，過ぎていない．
 * 完了済みと，締め切りなしのタスクは，過ぎていないものとして扱う
 *
 * @param today 今日の日付．yyyy-MM-dd
 */
export function isOverdue(task: Task, today: string): boolean {
  return (
    task.completedAt === null && task.deadline !== null && task.deadline < today
  )
}

/**
 * yyyy-MM-dd を，一覧に出す形にする．"2026-10-15" → "10/15（木）"．
 * 今年でない日付には年を付ける．"2027-01-08" → "2027/1/8（金）"．
 * 年末に年明けの締め切りを入れたとき，今年の 1 月と取りちがえないようにするため
 *
 * @param today 今日の日付．yyyy-MM-dd．年が同じかどうかを見るのに使う
 */
export function formatDay(isoDate: string, today: string): string {
  const [year, month, day] = isoDate.split('-').map(Number)
  const weekday = WEEKDAY_LABELS[fromDbDayOfWeek(fromISODate(isoDate).getDay())]
  const monthDay = `${month}/${day}（${weekday}）`
  return isoDate.slice(0, 4) === today.slice(0, 4)
    ? monthDay
    : `${year}/${monthDay}`
}

/** 締め切りを，一覧に出す形にする．締め切りなし（null）なら，そのことを文で返す */
export function formatDeadline(deadline: string | null, today: string): string {
  return deadline === null ? '締め切りなし' : formatDay(deadline, today)
}

/**
 * 完了にした日時（時刻帯つき）を，端末の時計での日付 yyyy-MM-dd にする．
 * サーバーは UTC で返すので，文字列の先頭を切り出すと，日本の朝 9 時までの分が前の日になる
 */
export function toLocalDay(completedAt: string): string {
  return toISODate(new Date(completedAt))
}

/** 完了済みのタスクの，1 か月ぶんのまとまり */
export type CompletedMonthGroup = {
  /** 完了にした月．yyyy-MM */
  month: string
  /** その月に完了にしたタスク．完了にした日時の新しい順 */
  tasks: CompletedTask[]
}

/**
 * 完了済みのタスクを，完了にした月ごとに分ける．月も，月の中も，新しい順．
 * 月は端末の時計で決める．渡された配列の並びには頼らず，ここで並べ直す．
 * 渡された配列は書き換えない
 */
export function groupCompletedByMonth(
  tasks: CompletedTask[],
): CompletedMonthGroup[] {
  const sorted = [...tasks].sort((a, b) => {
    // 日時の文字列は秒の下の桁数が揃っていないことがあるので，文字列のままでは比べず，時刻に直して比べる
    const diff =
      new Date(b.completedAt).getTime() - new Date(a.completedAt).getTime()
    // 同じ時刻なら，後に登録したものを先にする．並びが毎回同じになるようにするため
    return diff !== 0 ? diff : b.id - a.id
  })

  const groups: CompletedMonthGroup[] = []
  for (const task of sorted) {
    const month = toLocalDay(task.completedAt).slice(0, 7)
    const last = groups[groups.length - 1]
    // 新しい順に並んでいるので，同じ月のタスクは続けて現れる．直前のまとまりと月が同じなら，そこへ足す
    if (last && last.month === month) {
      last.tasks.push(task)
    } else {
      groups.push({ month, tasks: [task] })
    }
  }
  return groups
}

/** yyyy-MM を，月の見出しに出す形にする．"2026-10" → "2026 年 10 月" */
export function formatMonth(month: string): string {
  const [year, monthNumber] = month.split('-').map(Number)
  return `${year} 年 ${monthNumber} 月`
}
