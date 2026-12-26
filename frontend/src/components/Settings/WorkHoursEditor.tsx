import { useEffect, useState } from 'react'
import { ValidationError } from '../../api/tasks'
import {
  deleteWorkHours,
  fetchWorkHours,
  putWorkHours,
  type WorkHours,
} from '../../api/workHours'
import { useSnackbar } from '../../contexts/SnackbarProvider'
import { WEEKDAY_LABELS, toDbDayOfWeek } from '../../functions/week'
import Button from '../Common/Button'
import WorkHoursDay, { type WorkHoursInput } from './WorkHoursDay'
import './WorkHoursEditor.css'

/**
 * 取得した稼働時間を，7曜日ぶんの入力に直す．並びは画面上の順番（0:月曜 〜 6:日曜）．
 * 取得した中に無い曜日は，「作業しない」にする
 */
function toInputs(hours: WorkHours[]): WorkHoursInput[] {
  return WEEKDAY_LABELS.map((_, dayIndex) => {
    const found = hours.find((h) => h.dayOfWeek === toDbDayOfWeek(dayIndex))
    return found
      ? { enabled: true, startTime: found.startTime, endTime: found.endTime }
      : { enabled: false, startTime: '', endTime: '' }
  })
}

/**
 * 入力が，サーバーに入っている内容から変わったか．
 * どちらも「作業しない」なら，欄に残っている時刻が違っても，変わっていないと見なす
 */
function isChanged(input: WorkHoursInput, saved: WorkHoursInput): boolean {
  if (!input.enabled && !saved.enabled) return false
  return (
    input.enabled !== saved.enabled ||
    input.startTime !== saved.startTime ||
    input.endTime !== saved.endTime
  )
}

/** 変わった曜日を，画面上の順番（0:月曜 〜 6:日曜）で返す */
function findChangedDays(
  inputs: WorkHoursInput[],
  saved: WorkHoursInput[],
): number[] {
  return inputs
    .map((_, dayIndex) => dayIndex)
    .filter((dayIndex) => isChanged(inputs[dayIndex], saved[dayIndex]))
}

/** 1曜日ぶんをサーバーに反映する．作業する日なら登録し，しない日なら解除する */
function saveDay(dayIndex: number, input: WorkHoursInput): Promise<unknown> {
  const dayOfWeek = toDbDayOfWeek(dayIndex)
  return input.enabled
    ? putWorkHours(dayOfWeek, {
        startTime: input.startTime,
        endTime: input.endTime,
      })
    : deleteWorkHours(dayOfWeek)
}

/** 保存の失敗を，列の下に出す1つの文にする */
function toMessage(reason: unknown): string {
  // 400 は項目ごとのメッセージで返る．1列にまとめて出すので，分けずにつなげる
  if (reason instanceof ValidationError) {
    return Object.values(reason.fields).join(' ')
  }
  return (reason as Error).message
}

/** 曜日ごとの稼働時間を，週の画面と同じ並びの7列で編集する */
function WorkHoursEditor() {
  // 7曜日ぶんの入力．添字は画面上の順番（0:月曜 〜 6:日曜）．取得が済むまでは null
  const [inputs, setInputs] = useState<WorkHoursInput[] | null>(null)
  // サーバーに入っている内容．入力と比べて，変わった曜日だけを保存するために持つ
  const [saved, setSaved] = useState<WorkHoursInput[] | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  // 曜日ごとの，保存に失敗したときのメッセージ．添字は画面上の順番．失敗していない曜日は undefined
  const [errors, setErrors] = useState<(string | undefined)[]>([])
  // 保存の通信中は true．その間は入力もボタンも押せなくする
  const [saving, setSaving] = useState(false)
  const snackbar = useSnackbar()

  useEffect(() => {
    let current = true
    fetchWorkHours()
      .then((fetched) => {
        if (!current) return
        const fetchedInputs = toInputs(fetched)
        setInputs(fetchedInputs)
        setSaved(fetchedInputs)
      })
      .catch((e: Error) => {
        if (current) setLoadError(e.message)
      })
    return () => {
      current = false
    }
  }, [])

  /** 1曜日ぶんの入力を差し替える．ほかの曜日はそのまま */
  function changeDay(dayIndex: number, value: WorkHoursInput) {
    // 取得が済むまでは欄が出ないので，null のまま呼ばれることはない．型から null を外すための確認
    if (!inputs) return
    setInputs(inputs.map((input, i) => (i === dayIndex ? value : input)))
  }

  /**
   * 変わった曜日だけをサーバーに送る．1つが失敗しても残りは最後まで送り，
   * 通った曜日は保存済みにして，失敗した曜日にだけメッセージを出す
   */
  async function handleSave() {
    if (!inputs || !saved) return
    const changedDays = findChangedDays(inputs, saved)
    setSaving(true)
    const results = await Promise.allSettled(
      changedDays.map((dayIndex) => saveDay(dayIndex, inputs[dayIndex])),
    )
    const nextSaved = [...saved]
    const nextErrors: (string | undefined)[] = inputs.map(() => undefined)
    // 結果は送った順に並ぶので，同じ位置の changedDays が，その結果の曜日になる
    results.forEach((result, n) => {
      const dayIndex = changedDays[n]
      if (result.status === 'fulfilled') {
        nextSaved[dayIndex] = inputs[dayIndex]
      } else {
        nextErrors[dayIndex] = toMessage(result.reason)
      }
    })
    setSaved(nextSaved)
    setErrors(nextErrors)
    setSaving(false)
    if (results.every((result) => result.status === 'fulfilled')) {
      snackbar.show('稼働時間を保存しました')
    }
  }

  if (loadError) return <p className="error">{loadError}</p>
  if (!inputs || !saved) return <p>読み込み中…</p>

  const changedDays = findChangedDays(inputs, saved)

  return (
    <div className="work-hours-editor">
      <div className="work-hours-editor-days">
        {inputs.map((input, dayIndex) => (
          <WorkHoursDay
            key={WEEKDAY_LABELS[dayIndex]}
            label={WEEKDAY_LABELS[dayIndex]}
            value={input}
            error={errors[dayIndex]}
            disabled={saving}
            onChange={(value) => changeDay(dayIndex, value)}
          />
        ))}
      </div>
      <div className="work-hours-editor-actions">
        <Button
          variant="primary"
          onClick={handleSave}
          disabled={saving || changedDays.length === 0}
        >
          {saving ? '保存中…' : '保存'}
        </Button>
      </div>
    </div>
  )
}

export default WorkHoursEditor
