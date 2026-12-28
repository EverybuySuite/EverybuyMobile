# Android endpoint audit, 28 December 2026

The frozen EverybuyServer contract in `../everybuy-backend/docs/API_CONTRACT.md` governs these routes. Paths below are relative to `/api/v1/`. This table includes the two invitation calls replaced during M-02.

## Account and session

Keep the following methods and paths global. M-04 must read memberships from the global profile and select a business before showing business data. M-09 keeps profile updates limited to the account name. Confirm the two-factor challenge type in M-04 because the contract describes email OTP and Android currently uses TOTP.

- `GET auth/get-session`
- `GET auth/organization/get-invitation`
- `GET me`
- `PATCH me`
- `POST auth/organization/accept-invitation`
- `POST auth/request-password-reset`
- `POST auth/reset-password`
- `POST auth/send-verification-email`
- `POST auth/sign-in/email`
- `POST auth/sign-out`
- `POST auth/two-factor/verify-totp`

## Organization

All replacements are under `auth/organization/`. M-02 replaces preview and acceptance. M-10 replaces the remaining staff calls. Use the selected organization ID for team operations, the membership ID for role changes, and the invitation ID for cancellation. There is no global staff activation flag.

| Retired request | Replacement |
|---|---|
| `DELETE staff/invitations/{id}` | `POST cancel-invitation` |
| `GET staff` | `GET list-members` |
| `GET staff/invitations` | `GET list-invitations` |
| `GET staff/invite/preview` | `GET get-invitation` |
| `PATCH staff/{staffId}` | `POST update-member-role or remove-member` |
| `POST staff/invite` | `POST invite-member` |
| `POST staff/invite/accept` | `POST accept-invitation` |

Preview uses GET query parameter `id`. Acceptance uses POST JSON field `invitationId` and requires a verified session. Refresh the profile after acceptance. The backend emails an HTTPS link on BETTER_AUTH_URL. Android assumes that host matches the configured API host. Automatic opening also requires the deployment to publish Android App Links association data.

## Business operations

In M-06 prepend `businesses/{businessId}/` to each route below, preserving its method and suffix. Reuse the action’s request ID on retries for sales, stock additions and adjustments, repayments and expenses.

- `GET audit`
- `GET brands`
- `POST brands`
- `PATCH brands/{id}`
- `GET categories`
- `POST categories`
- `PATCH categories/{id}`
- `GET customers`
- `POST customers`
- `PATCH customers/update/{id}`
- `GET customers/{id}`
- `POST customers/{id}/repayments`
- `GET customers/{id}/statement`
- `GET expenses`
- `POST expenses`
- `GET products`
- `POST products`
- `GET products/{id}`
- `PATCH products/{id}`
- `GET reports/monthly`
- `GET reports/overview`
- `GET reports/profit`
- `GET sales`
- `POST sales`
- `GET sales/summary`
- `GET sales/{id}`
- `GET settings/shop`
- `PATCH settings/shop/{id}`
- `GET stock-takes`
- `POST stock-takes`
- `GET stock-takes/{id}`
- `POST stock-takes/{id}/cancel`
- `POST stock-takes/{id}/finalize`
- `PATCH stock-takes/{id}/items/{itemId}/count`
- `POST stock/additions`
- `POST stock/adjustments`
- `GET stock/movements`
- `GET stock/movements/{id}`
- `GET suppliers`
- `POST suppliers/add`
- `PATCH suppliers/update/{id}`
