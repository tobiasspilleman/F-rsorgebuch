import { expect, test, type Page } from '@playwright/test'

/**
 * M1-Abnahme im Browser: Zwei Nutzer, ein Buch, jede Aktion steht prüfbar im Protokoll.
 * Passkeys laufen über einen virtuellen Authenticator von Chromium (CDP WebAuthn).
 */

const password = 'E2E-Passwort-12345'
const unique = () => Math.random().toString(36).slice(2, 10)

async function addVirtualAuthenticator(page: Page) {
  const cdp = await page.context().newCDPSession(page)
  await cdp.send('WebAuthn.enable')
  await cdp.send('WebAuthn.addVirtualAuthenticator', {
    options: {
      protocol: 'ctap2',
      transport: 'internal',
      hasResidentKey: true,
      hasUserVerification: true,
      isUserVerified: true,
      automaticPresenceSimulation: true,
    },
  })
}

async function register(page: Page, name: string, email: string) {
  await page.goto('/registrieren')
  await page.getByLabel('Name').fill(name)
  await page.getByLabel('E-Mail').fill(email)
  await page.getByLabel('Passwort').fill(password)
  await page.getByRole('button', { name: 'Konto anlegen' }).click()
  await expect(page.getByRole('heading', { name: 'Sicherheit' })).toBeVisible()
}

test('zwei Nutzer, ein Buch, Protokoll prüfbar, Passkey-Anmeldung', async ({ browser }) => {
  const verwalterEmail = `verwalter-${unique()}@example.test`
  const schwesterEmail = `schwester-${unique()}@example.test`

  // Zweite Person registriert sich in eigenem Browserkontext
  const schwesterCtx = await browser.newContext()
  const schwester = await schwesterCtx.newPage()
  await register(schwester, 'Schwester E2E', schwesterEmail)

  // Verwalter: registrieren, ohne zweiten Faktor kein Buch
  const verwalterCtx = await browser.newContext()
  const page = await verwalterCtx.newPage()
  await addVirtualAuthenticator(page)
  await register(page, 'Verwalter E2E', verwalterEmail)

  await page.getByRole('link', { name: 'Bücher' }).click()
  await page.getByLabel('Betreute Person').fill('Testperson E2E')
  await page.getByRole('button', { name: 'Buch anlegen' }).click()
  await expect(page.getByRole('alert')).toContainText('zweiten Faktor')

  // Passkey einrichten
  await page.getByRole('link', { name: 'Sicherheit' }).click()
  await page.getByRole('button', { name: 'Passkey hinzufügen' }).click()
  await expect(page.getByText('Passkey gespeichert.')).toBeVisible()
  await expect(page.getByText('Gespeichert: 1')).toBeVisible()

  // Abmelden, mit Passkey wieder anmelden
  await page.getByRole('button', { name: 'Abmelden' }).click()
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible()
  await page.getByRole('button', { name: 'Mit Passkey anmelden' }).click()
  await expect(page.getByRole('heading', { name: 'Bücher' })).toBeVisible()

  // Buch anlegen
  await page.getByLabel('Betreute Person').fill('Testperson E2E')
  await page.getByLabel('Gerichtsaktenzeichen').fill('XVII 1/26')
  await page.getByRole('button', { name: 'Buch anlegen' }).click()
  await page.getByRole('link', { name: 'Testperson E2E' }).click()
  await expect(page.getByText('Deine Rolle: Verwalter')).toBeVisible()

  // Zweite Person hinzufügen und Rolle ändern
  await page.getByLabel('E-Mail der Person').fill(schwesterEmail)
  await page.getByRole('combobox', { name: 'Rolle', exact: true }).selectOption('LESEND')
  await page.getByRole('button', { name: 'Hinzufügen' }).click()
  await page.getByLabel('Rolle von Schwester E2E').selectOption('MITWIRKEND')
  await expect(page.getByTestId('audit-entry')).toHaveCount(4)

  // Protokoll prüfen
  await page.getByRole('button', { name: 'Kette prüfen' }).click()
  await expect(page.getByText('Kette intakt: 4 Einträge geprüft')).toBeVisible()

  // Zweite Person sieht Buch, Rolle und dasselbe Protokoll
  await schwester.goto('/')
  await schwester.getByRole('link', { name: 'Testperson E2E' }).click()
  await expect(schwester.getByText('Deine Rolle: Mitwirkend')).toBeVisible()
  await expect(schwester.getByTestId('audit-entry')).toHaveCount(4)
  await expect(schwester.getByRole('button', { name: 'Hinzufügen' })).toHaveCount(0)
  await schwester.getByRole('button', { name: 'Kette prüfen' }).click()
  await expect(schwester.getByText('Kette intakt')).toBeVisible()

  await schwesterCtx.close()
  await verwalterCtx.close()
})
