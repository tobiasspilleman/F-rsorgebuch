import { csrfFetch } from './csrf'

/** base64url ohne Auffüllzeichen, wie es Spring Security für WebAuthn verwendet. */
export function toBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer)
  let binary = ''
  for (const b of bytes) binary += String.fromCharCode(b)
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

export function fromBase64Url(value: string): ArrayBuffer {
  const base64 = value.replace(/-/g, '+').replace(/_/g, '/')
  const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4)
  const binary = atob(padded)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i)
  return bytes.buffer
}

type CredentialDescriptorJson = { id: string; type: PublicKeyCredentialType; transports?: AuthenticatorTransport[] }

function descriptors(list?: CredentialDescriptorJson[]): PublicKeyCredentialDescriptor[] | undefined {
  return list?.map((c) => ({ ...c, id: fromBase64Url(c.id) }))
}

export function passkeysSupported(): boolean {
  return typeof window !== 'undefined' && 'PublicKeyCredential' in window
}

/** Registriert einen Passkey für den angemeldeten Nutzer. */
export async function registerPasskey(label: string): Promise<void> {
  const optionsRes = await csrfFetch('/webauthn/register/options', { method: 'POST' })
  if (!optionsRes.ok) throw new Error(`HTTP_${optionsRes.status}`)
  const options = await optionsRes.json()

  const credential = (await navigator.credentials.create({
    publicKey: {
      ...options,
      challenge: fromBase64Url(options.challenge),
      user: { ...options.user, id: fromBase64Url(options.user.id) },
      excludeCredentials: descriptors(options.excludeCredentials),
    },
  })) as PublicKeyCredential | null
  if (!credential) throw new Error('PASSKEY_CANCELLED')

  const response = credential.response as AuthenticatorAttestationResponse
  const body = {
    publicKey: {
      credential: {
        id: credential.id,
        rawId: toBase64Url(credential.rawId),
        response: {
          attestationObject: toBase64Url(response.attestationObject),
          clientDataJSON: toBase64Url(response.clientDataJSON),
          transports: response.getTransports ? response.getTransports() : [],
        },
        type: credential.type,
        clientExtensionResults: credential.getClientExtensionResults(),
        authenticatorAttachment: credential.authenticatorAttachment,
      },
      label,
    },
  }
  const res = await csrfFetch('/webauthn/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (!res.ok) throw new Error(`HTTP_${res.status}`)
}

/** Meldet mit einem Passkey an (ohne E-Mail, auffindbarer Schlüssel). */
export async function loginWithPasskey(): Promise<void> {
  const optionsRes = await csrfFetch('/webauthn/authenticate/options', { method: 'POST' })
  if (!optionsRes.ok) throw new Error(`HTTP_${optionsRes.status}`)
  const options = await optionsRes.json()

  const credential = (await navigator.credentials.get({
    publicKey: {
      ...options,
      challenge: fromBase64Url(options.challenge),
      allowCredentials: descriptors(options.allowCredentials),
    },
  })) as PublicKeyCredential | null
  if (!credential) throw new Error('PASSKEY_CANCELLED')

  const response = credential.response as AuthenticatorAssertionResponse
  const body = {
    id: credential.id,
    rawId: toBase64Url(credential.rawId),
    response: {
      authenticatorData: toBase64Url(response.authenticatorData),
      clientDataJSON: toBase64Url(response.clientDataJSON),
      signature: toBase64Url(response.signature),
      userHandle: response.userHandle ? toBase64Url(response.userHandle) : null,
    },
    credType: credential.type,
    clientExtensionResults: credential.getClientExtensionResults(),
    authenticatorAttachment: credential.authenticatorAttachment,
  }
  const res = await csrfFetch('/login/webauthn', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  if (!res.ok) throw new Error('INVALID_CREDENTIALS')
}
