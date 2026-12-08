import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, NavLink, Navigate, Route, Routes, useNavigate, useParams } from 'react-router-dom'
import { api } from '../lib/api.js'

const emptyData = { equipment: [], categories: [], laboratories: [], users: [] }
const statusLabels = { AVAILABLE: 'Disponible', LOANED: 'Prestado', MAINTENANCE: 'En mantenimiento', RETIRED: 'Retirado' }

function errorMessage(error) {
  if (error.response?.status === 409) return 'No se puede completar: el registro ya existe o está en uso.'
  if (error.response?.status === 403) return 'No tienes permiso para realizar esta acción.'
  if (error.response?.status === 400) return 'Revisa los datos e inténtalo de nuevo.'
  if (error.response?.status === 401) return 'Credenciales incorrectas o sesión expirada.'
  return 'No fue posible conectar con el servicio. Inténtalo de nuevo.'
}

export default function App() {
  const [session, setSession] = useState(null)
  const [data, setData] = useState(emptyData)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const navigate = useNavigate()
  const admin = session?.user.role === 'SUPER_ADMIN'

  const logout = useCallback(() => {
    setSession(null)
    setData(emptyData)
    setError('')
    navigate('/login')
  }, [navigate])

  const request = useCallback(async (method, url, body) => {
    try {
      return (await api.request({ method, url, data: body, headers: session ? { Authorization: `Bearer ${session.accessToken}` } : {} })).data
    } catch (cause) {
      if (cause.response?.status === 401 && session) logout()
      throw cause
    }
  }, [logout, session])

  const refresh = useCallback(async () => {
    if (!session) return
    setLoading(true)
    setError('')
    try {
      const [equipment, categories, laboratories, users] = await Promise.all([
        request('get', '/equipment'), request('get', '/categories'), request('get', '/laboratories'),
        admin ? request('get', '/users') : Promise.resolve([]),
      ])
      setData({ equipment, categories, laboratories, users })
    } catch (cause) { setError(errorMessage(cause)) } finally { setLoading(false) }
  }, [admin, request, session])

  useEffect(() => { refresh() }, [refresh])
  useEffect(() => {
    if (!session) return undefined
    const timer = window.setTimeout(logout, session.expiresIn * 1000)
    return () => window.clearTimeout(timer)
  }, [session, logout])

  async function login(username, password) {
    const next = await request('post', '/auth/login', { username, password })
    setSession(next)
    navigate('/')
  }

  if (!session) return <Routes><Route path="/login" element={<Login onLogin={login} />} /><Route path="*" element={<Navigate to="/login" replace />} /></Routes>

  const shared = { data, request, refresh, admin }
  return <div className="shell">
    <aside className="sidebar">
      <div><p className="eyebrow">LABCONNECT</p><h1>InventLab</h1><p className="muted">Inventario de laboratorios</p></div>
      <nav aria-label="Navegación principal">
        <NavLink end to="/">Resumen</NavLink><NavLink to="/equipment">Equipos</NavLink>
        <NavLink to="/categories">Categorías</NavLink><NavLink to="/laboratories">Laboratorios</NavLink>
        {admin && <NavLink to="/users">Usuarios</NavLink>}
      </nav>
      <div className="account"><strong>{session.user.username}</strong><span>{admin ? 'Superadministrador' : 'Almacenista'}</span><button className="text-button" onClick={logout}>Cerrar sesión</button></div>
    </aside>
    <main className="content">
      {error && <div className="notice error" role="alert">{error} <button onClick={refresh}>Reintentar</button></div>}
      {loading && <p role="status">Cargando información…</p>}
      <Routes>
        <Route path="/" element={<Dashboard data={data} />} />
        <Route path="/equipment" element={<EquipmentPage {...shared} />} />
        <Route path="/equipment/:id" element={<EquipmentDetail {...shared} />} />
        <Route path="/categories" element={<CatalogPage {...shared} kind="categories" />} />
        <Route path="/laboratories" element={<CatalogPage {...shared} kind="laboratories" />} />
        <Route path="/users" element={admin ? <UsersPage {...shared} /> : <Navigate to="/" replace />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </main>
  </div>
}

function Login({ onLogin }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event) {
    event.preventDefault(); setError(''); setBusy(true)
    const form = new FormData(event.currentTarget)
    try { await onLogin(form.get('username'), form.get('password')) } catch (cause) { setError(errorMessage(cause)) } finally { setBusy(false) }
  }
  return <main className="login-page"><section className="login-card"><p className="eyebrow">LABCONNECT</p><h1>InventLab</h1><p>Accede para administrar el inventario de tus laboratorios.</p>
    <form onSubmit={submit}><label>Usuario<input name="username" autoComplete="username" required maxLength={100} /></label>
      <label>Contraseña<input name="password" type="password" autoComplete="current-password" required /></label>
      {error && <p className="error-text" role="alert">{error}</p>}<button className="primary" disabled={busy}>{busy ? 'Ingresando…' : 'Iniciar sesión'}</button>
    </form></section></main>
}

function PageHeader({ title, description }) { return <header className="page-header"><p className="eyebrow">INVENTARIO</p><h2>{title}</h2><p>{description}</p></header> }
function Empty({ children = 'Todavía no hay registros.' }) { return <p className="empty">{children}</p> }
function ErrorText({ message }) { return message && <p className="error-text" role="alert">{message}</p> }
function Status({ active }) { return <span className={active ? 'badge success' : 'badge muted-badge'}>{active ? 'Activo' : 'Inactivo'}</span> }

function Dashboard({ data }) {
  const available = data.equipment.filter(item => item.status === 'AVAILABLE').length
  const grouped = useMemo(() => data.categories.map(category => ({ name: category.name, count: data.equipment.filter(item => item.categoryId === category.id).length })), [data])
  const locations = useMemo(() => data.laboratories.map(lab => ({ name: lab.name, count: data.equipment.filter(item => item.laboratoryId === lab.id).length })), [data])
  return <><PageHeader title="Resumen" description="Consulta el estado general del inventario." />
    <div className="metrics"><article><span>Equipos registrados</span><strong>{data.equipment.length}</strong></article><article><span>Disponibles</span><strong>{available}</strong></article><article><span>Laboratorios activos</span><strong>{data.laboratories.filter(item => item.active).length}</strong></article></div>
    <div className="columns"><section className="panel"><h3>Por categoría</h3>{grouped.length ? grouped.map(item => <div className="summary-row" key={item.name}><span>{item.name}</span><strong>{item.count}</strong></div>) : <Empty />}</section>
      <section className="panel"><h3>Por laboratorio</h3>{locations.length ? locations.map(item => <div className="summary-row" key={item.name}><span>{item.name}</span><strong>{item.count}</strong></div>) : <Empty />}</section></div>
  </>
}

function CatalogPage({ data, request, refresh, admin, kind }) {
  const isLab = kind === 'laboratories'
  const [editing, setEditing] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  useEffect(() => { setEditing(null); setError('') }, [kind])
  async function submit(event) {
    event.preventDefault(); setBusy(true); setError('')
    const form = new FormData(event.currentTarget)
    const payload = { name: form.get('name').trim(), ...(isLab ? { location: form.get('location').trim() } : {}) }
    try {
      await request(editing ? 'patch' : 'post', `/${kind}${editing ? `/${editing.id}` : ''}`, payload)
      event.target.reset(); setEditing(null); await refresh()
    } catch (cause) { setError(errorMessage(cause)) } finally { setBusy(false) }
  }
  async function deactivate(item) {
    if (!window.confirm(`¿Desactivar ${item.name}?`)) return
    try { await request('delete', `/${kind}/${item.id}`); await refresh() } catch (cause) { setError(errorMessage(cause)) }
  }
  return <><PageHeader title={isLab ? 'Laboratorios' : 'Categorías'} description={isLab ? 'Administra las ubicaciones de los equipos.' : 'Organiza los equipos por categoría.'} />
    {admin && <section className="panel"><h3>{editing ? 'Editar registro' : 'Nuevo registro'}</h3><form key={`${kind}-${editing?.id || 'new'}`} onSubmit={submit} className="form-grid">
      <label>Nombre<input name="name" required maxLength={100} defaultValue={editing?.name} /></label>
      {isLab && <label>Ubicación<input name="location" required maxLength={200} defaultValue={editing?.location} /></label>}
      <div className="form-actions"><button className="primary" disabled={busy}>{editing ? 'Guardar cambios' : 'Agregar'}</button>{editing && <button type="button" onClick={() => setEditing(null)}>Cancelar</button>}</div>
    </form></section>}
    <ErrorText message={error} /><section className="panel"><h3>Registros</h3>{data[kind].length ? <div className="table-wrap"><table><thead><tr><th>Nombre</th>{isLab && <th>Ubicación</th>}<th>Estado</th>{admin && <th>Acciones</th>}</tr></thead><tbody>
      {data[kind].map(item => <tr key={item.id}><td>{item.name}</td>{isLab && <td>{item.location}</td>}<td><Status active={item.active} /></td>{admin && <td className="actions"><button onClick={() => setEditing(item)}>Editar</button>{item.active && <button onClick={() => deactivate(item)}>Desactivar</button>}</td>}</tr>)}
    </tbody></table></div> : <Empty />}</section>
  </>
}

function EquipmentPage({ data, request, refresh, admin }) {
  const [editing, setEditing] = useState(null)
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState('')
  const [lab, setLab] = useState('')
  const [status, setStatus] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const rows = data.equipment.filter(item => (!search || `${item.name} ${item.code}`.toLowerCase().includes(search.toLowerCase())) && (!category || item.categoryId === Number(category)) && (!lab || item.laboratoryId === Number(lab)) && (!status || item.status === status))
  async function submit(event) {
    event.preventDefault(); setBusy(true); setError('')
    const form = new FormData(event.currentTarget)
    const payload = { name: form.get('name').trim(), description: form.get('description'), categoryId: Number(form.get('categoryId')) }
    if (!editing) { payload.code = form.get('code').trim(); payload.laboratoryId = Number(form.get('laboratoryId')) }
    try { await request(editing ? 'patch' : 'post', `/equipment${editing ? `/${editing.id}` : ''}`, payload); event.target.reset(); setEditing(null); await refresh() }
    catch (cause) { setError(errorMessage(cause)) } finally { setBusy(false) }
  }
  return <><PageHeader title="Equipos" description="Consulta, registra y localiza los activos del laboratorio." />
    {admin && <section className="panel"><h3>{editing ? 'Editar equipo' : 'Registrar equipo'}</h3><form key={editing?.id || 'new'} onSubmit={submit} className="form-grid">
      {!editing && <label>Código<input name="code" maxLength={100} required /></label>}<label>Nombre<input name="name" required maxLength={150} defaultValue={editing?.name} /></label>
      <label>Categoría<select name="categoryId" defaultValue={editing?.categoryId || ''} required><option value="">Selecciona</option>{data.categories.filter(item => item.active).map(item => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>
      {!editing && <label>Laboratorio<select name="laboratoryId" defaultValue="" required><option value="">Selecciona</option>{data.laboratories.filter(item => item.active).map(item => <option value={item.id} key={item.id}>{item.name}</option>)}</select></label>}
      <label className="wide">Descripción<textarea name="description" maxLength={2000} defaultValue={editing?.description || ''} /></label>
      <div className="form-actions"><button className="primary" disabled={busy}>{editing ? 'Guardar cambios' : 'Registrar equipo'}</button>{editing && <button type="button" onClick={() => setEditing(null)}>Cancelar</button>}</div>
    </form></section>}
    <ErrorText message={error} /><section className="panel"><div className="section-title"><h3>Inventario</h3><span>{rows.length} equipos</span></div>
      <div className="filters"><label>Buscar<input value={search} onChange={e => setSearch(e.target.value)} placeholder="Nombre o código" /></label>
      <label>Categoría<select value={category} onChange={e => setCategory(e.target.value)}><option value="">Todas</option>{data.categories.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
      <label>Laboratorio<select value={lab} onChange={e => setLab(e.target.value)}><option value="">Todos</option>{data.laboratories.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}</select></label>
      <label>Estado<select value={status} onChange={e => setStatus(e.target.value)}><option value="">Todos</option>{Object.entries(statusLabels).map(([key, value]) => <option key={key} value={key}>{value}</option>)}</select></label></div>
      {rows.length ? <div className="table-wrap"><table><thead><tr><th>Código</th><th>Equipo</th><th>Categoría</th><th>Laboratorio</th><th>Estado</th><th>Acciones</th></tr></thead><tbody>{rows.map(item => <tr key={item.id}><td>{item.code}</td><td><Link to={`/equipment/${item.id}`}>{item.name}</Link></td><td>{data.categories.find(x => x.id === item.categoryId)?.name}</td><td>{data.laboratories.find(x => x.id === item.laboratoryId)?.name}</td><td><span className="badge">{statusLabels[item.status]}</span></td><td className="actions"><Link to={`/equipment/${item.id}`}>Detalle</Link>{admin && <button onClick={() => setEditing(item)}>Editar</button>}</td></tr>)}</tbody></table></div> : <Empty>No hay equipos para estos filtros.</Empty>}
    </section></>
}

function EquipmentDetail({ data, request, refresh, admin }) {
  const { id } = useParams()
  const item = data.equipment.find(e => e.id === Number(id))
  const [error, setError] = useState('')
  async function transfer(event) {
    event.preventDefault(); setError('')
    try { await request('patch', `/equipment/${id}/location`, { laboratoryId: Number(new FormData(event.currentTarget).get('laboratoryId')) }); await refresh() } catch (cause) { setError(errorMessage(cause)) }
  }
  async function retire() {
    if (!window.confirm(`¿Retirar ${item.name}?`)) return
    try { await request('delete', `/equipment/${id}`); await refresh() } catch (cause) { setError(errorMessage(cause)) }
  }
  if (!item) return <><PageHeader title="Detalle de equipo" description="El equipo no está disponible o no existe." /><Link to="/equipment">Volver al inventario</Link></>
  return <><Link to="/equipment">← Volver al inventario</Link><PageHeader title={item.name} description={item.code} /><ErrorText message={error} />
    <section className="panel"><dl className="details"><div><dt>Estado</dt><dd>{statusLabels[item.status]}</dd></div><div><dt>Categoría</dt><dd>{data.categories.find(x => x.id === item.categoryId)?.name}</dd></div><div><dt>Laboratorio</dt><dd>{data.laboratories.find(x => x.id === item.laboratoryId)?.name}</dd></div><div><dt>Descripción</dt><dd>{item.description || 'Sin descripción'}</dd></div></dl>
      {admin && item.status !== 'RETIRED' && <button className="danger" onClick={retire}>Retirar equipo</button>}</section>
    {item.status !== 'RETIRED' && <section className="panel"><h3>Trasladar equipo</h3><form onSubmit={transfer} className="inline-form"><label>Laboratorio de destino<select name="laboratoryId" required defaultValue=""><option value="">Selecciona</option>{data.laboratories.filter(lab => lab.active).map(lab => <option key={lab.id} value={lab.id}>{lab.name}</option>)}</select></label><button className="primary">Trasladar</button></form></section>}
  </>
}

function UsersPage({ data, request, refresh }) {
  const [editing, setEditing] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  async function submit(event) {
    event.preventDefault(); setBusy(true); setError('')
    const form = new FormData(event.currentTarget)
    const payload = { username: form.get('username').trim(), role: form.get('role') }
    if (form.get('password')) payload.password = form.get('password')
    try { await request(editing ? 'patch' : 'post', `/users${editing ? `/${editing.id}` : ''}`, payload); event.target.reset(); setEditing(null); await refresh() }
    catch (cause) { setError(errorMessage(cause)) } finally { setBusy(false) }
  }
  async function toggle(user) {
    if (!window.confirm(`¿${user.active ? 'Desactivar' : 'Activar'} a ${user.username}?`)) return
    try { await request('patch', `/users/${user.id}/status`, { active: !user.active }); await refresh() } catch (cause) { setError(errorMessage(cause)) }
  }
  return <><PageHeader title="Usuarios" description="Administra el acceso y los roles de InventLab." />
    <section className="panel"><h3>{editing ? 'Editar usuario' : 'Nuevo usuario'}</h3><form key={editing?.id || 'new'} onSubmit={submit} className="form-grid">
      <label>Usuario<input name="username" required maxLength={100} defaultValue={editing?.username} /></label>
      <label>Contraseña {editing && '(dejar vacía para conservar)'}<input name="password" type="password" minLength={10} maxLength={72} required={!editing} autoComplete="new-password" /></label>
      <label>Rol<select name="role" defaultValue={editing?.role || 'ALMACENISTA'}><option value="ALMACENISTA">Almacenista</option><option value="SUPER_ADMIN">Superadministrador</option></select></label>
      <div className="form-actions"><button className="primary" disabled={busy}>{editing ? 'Guardar cambios' : 'Crear usuario'}</button>{editing && <button type="button" onClick={() => setEditing(null)}>Cancelar</button>}</div>
    </form></section><ErrorText message={error} /><section className="panel"><h3>Usuarios</h3>{data.users.length ? <div className="table-wrap"><table><thead><tr><th>Usuario</th><th>Rol</th><th>Estado</th><th>Acciones</th></tr></thead><tbody>{data.users.map(user => <tr key={user.id}><td>{user.username}</td><td>{user.role === 'SUPER_ADMIN' ? 'Superadministrador' : 'Almacenista'}</td><td><Status active={user.active} /></td><td className="actions"><button onClick={() => setEditing(user)}>Editar</button><button onClick={() => toggle(user)}>{user.active ? 'Desactivar' : 'Activar'}</button></td></tr>)}</tbody></table></div> : <Empty />}</section>
  </>
}
