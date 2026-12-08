import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import App from './App.jsx'
import { api } from '../lib/api.js'

vi.mock('../lib/api.js', () => ({ api: { request: vi.fn() } }))

afterEach(() => { cleanup(); vi.clearAllMocks() })
beforeEach(() => {
  api.request.mockImplementation(({ url }) => {
    if (url === '/auth/login') return Promise.resolve({ data: { accessToken: 'test-token', expiresIn: 1800, user: { username: 'operador', role: 'ALMACENISTA' } } })
    return Promise.resolve({ data: [] })
  })
})

describe('sesión', () => {
  it('permite ingresar y oculta usuarios al almacenista', async () => {
    render(<MemoryRouter><App /></MemoryRouter>)
    fireEvent.change(screen.getByLabelText('Usuario'), { target: { value: 'operador' } })
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'password' } })
    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))
    await screen.findByRole('heading', { name: 'Resumen' })
    expect(screen.queryByRole('link', { name: 'Usuarios' })).toBeNull()
    expect(screen.getByText('Almacenista')).toBeTruthy()
    await waitFor(() => expect(api.request).toHaveBeenCalledWith(expect.objectContaining({ url: '/equipment' })))
  })

  it('muestra error si las credenciales son incorrectas', async () => {
    api.request.mockRejectedValueOnce({ response: { status: 401 } })
    render(<MemoryRouter><App /></MemoryRouter>)
    fireEvent.change(screen.getByLabelText('Usuario'), { target: { value: 'operador' } })
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'incorrecta' } })
    fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }))
    expect((await screen.findByRole('alert')).textContent).toContain('Credenciales incorrectas')
  })
})
