import { useState } from 'react'
import Button from '../Common/Button'
import Tabs from '../Common/Tabs'
import RecurringEventBoard from './RecurringEventBoard'
import WorkHoursEditor from './WorkHoursEditor'
import './SettingsPage.css'

/** 設定画面のタブ．どの設定を出すかを選ぶ */
type SettingsTab = 'workHours' | 'recurring'

type Props = {
  /** 「戻る」が押されたとき */
  onBack: () => void
}

/** 設定画面．見出しと戻るボタンを出し，その下に，タブで選んだ設定を出す */
function SettingsPage({ onBack }: Props) {
  // 選ばれているタブ．設定画面を開くたびに，稼働時間から始める
  const [tab, setTab] = useState<SettingsTab>('workHours')

  return (
    <div className="settings">
      <header className="settings-nav">
        <Button onClick={onBack}>← 戻る</Button>
        <h1>設定</h1>
      </header>

      <Tabs
        tabs={[
          { key: 'workHours', label: '稼働時間' },
          { key: 'recurring', label: '繰り返し予定' },
        ]}
        selected={tab}
        onSelect={setTab}
      />
      {tab === 'workHours' ? <WorkHoursEditor /> : <RecurringEventBoard />}
    </div>
  )
}

export default SettingsPage
