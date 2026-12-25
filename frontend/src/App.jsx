import { useState } from 'react'
import './App.css'

function App() {
  const [statusText, setStatusText] = useState('Not checked')
  const [statusType, setStatusType] = useState('idle')
  const [backendMessage, setBackendMessage] = useState('')
  const [isChecking, setIsChecking] = useState(false)

  async function checkBackendConnection() {
    setIsChecking(true)
    setStatusText('Checking connection')
    setStatusType('checking')
    setBackendMessage('')

    try {
      const response = await fetch('/api/health')

      if (!response.ok) {
        throw new Error(`HTTP error ${response.status}`)
      }

      const data = await response.json()
      setStatusText('Backend connected')
      setStatusType('connected')
      setBackendMessage(data.message || '')
    } catch (error) {
      setStatusText('Connection failed')
      setStatusType('failed')
      setBackendMessage('Unable to reach the backend server on port 8080.')
    } finally {
      setIsChecking(false)
    }
  }

  return (
    <main className="page">
      <section className="card">
        <header className="header">
          <p className="badge">Phase 1 &middot; Environment Check</p>
          <h1>InfraResolve</h1>
          <h2>Infrastructure Issue Tracking and Resolution System</h2>
        </header>

        <p className="description">
          A role-based platform for colleges and organizations to report, track,
          and resolve campus and facility infrastructure issues efficiently.
        </p>

        <div className={`status-box status-${statusType}`}>
          <div className="status-row">
            <span className="status-label">Backend Status:</span>
            <span className="status-value">{statusText}</span>
          </div>
          {backendMessage && (
            <p className="status-detail">{backendMessage}</p>
          )}
        </div>

        <button
          type="button"
          className="check-button"
          onClick={checkBackendConnection}
          disabled={isChecking}
        >
          {isChecking ? 'Checking...' : 'Check Backend Connection'}
        </button>
      </section>
    </main>
  )
}

export default App
