import { describe, expect, it } from 'vitest'
import { fromBase64Url, toBase64Url } from './webauthn'
import { readCsrfToken } from './csrf'

describe('base64url', () => {
  it('kodiert ohne Auffüllzeichen und mit URL-sicheren Zeichen', () => {
    const bytes = new Uint8Array([0xfb, 0xff, 0xbf, 0x01])
    expect(toBase64Url(bytes.buffer)).toBe('-_-_AQ')
  })

  it('ist umkehrbar für alle Längen', () => {
    for (let len = 0; len < 40; len++) {
      const bytes = new Uint8Array(len).map((_, i) => (i * 37 + len) & 0xff)
      const back = new Uint8Array(fromBase64Url(toBase64Url(bytes.buffer)))
      expect(Array.from(back)).toEqual(Array.from(bytes))
    }
  })
})

describe('readCsrfToken', () => {
  it('liest das Cookie XSRF-TOKEN', () => {
    expect(readCsrfToken('a=1; XSRF-TOKEN=abc%3D; b=2')).toBe('abc=')
    expect(readCsrfToken('a=1')).toBeUndefined()
  })
})
