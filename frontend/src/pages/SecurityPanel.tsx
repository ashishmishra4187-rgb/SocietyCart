import { useRef, useState } from 'react'
import client from '../api/axiosClient'

export function SecurityPanel({ signedOut }: { signedOut: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [times, setTimes] = useState<number[]>([])
  const [error, setError] = useState('')
  async function show() {
    setTimes([])
    setError('')
    dialog.current?.showModal()
    try {
      const response = await client.get<number[]>('/api/auth/history')
      setTimes(response.data)
    } catch { setError('Could not load sign-ins.') }
  }
  async function revoke() {
    if (!window.confirm('End all your sessions, including this one?')) return
    try {
      await client.post('/api/auth/logout-all')
      dialog.current?.close()
      signedOut()
    } catch { setError('Unable to end all sessions. Please try again.') }
  }
  return <>
    <button type="button" title="Sign-in history and sessions" aria-label="Account security"
      onClick={() => void show()} style={{padding:8,cursor:'pointer',color:'inherit'}}>
      <svg aria-hidden="true" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
        <path d="M12 2 3 6v6c0 5 5 9 9 10 4-1 9-5 9-10V6zM8 12l3 3 5-6"/>
      </svg>
    </button>
    <dialog ref={dialog} aria-label="Account security" style={{margin:'auto',padding:24,borderRadius:20,width:'min(92vw,390px)',background:'white',color:'#153b36',boxShadow:'0 10px 60px #11292444'}}>
      <h2 style={{fontSize:20,fontWeight:700}}>Recent sign-ins</h2>
      <p style={{margin:'10px 0'}}>If a sign-in looks unfamiliar, end all sessions and secure your account.</p>
      {times.map((time,index) => <p key={index}>{new Date(time).toLocaleString()}</p>)}
      {error && <p role="alert">{error}</p>}
      <div style={{display:'flex',justifyContent:'space-between',marginTop:20}}>
        <button type="button" style={{color:'#ab271d'}} onClick={() => void revoke()}>Sign out everywhere</button>
        <button type="button" onClick={() => dialog.current?.close()}>Close</button>
      </div>
    </dialog>
  </>
}
