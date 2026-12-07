# IServeKo Test Plan

## Resident submits, official approves, resident sees status

1. Create or sign in as a resident.
2. Submit one document, complaint/report, borrowing, meeting, and Ronda request.
3. Confirm each request starts with Pending and uses server timestamps.
4. Sign in as an approved barangay official.
5. Approve a request and add remarks where supported.
6. Confirm an audit_logs document contains uid, action, collection, docId, and createdAt.
7. Sign back in as the resident.
8. Confirm the request status, official remarks, and notification are visible.

## Two officials approving the same borrow request

1. Create one borrow request with limited stock.
2. Sign in as Official A and Official B on separate devices or emulator profiles.
3. Open the same pending request at the same time.
4. Approve it from both devices.
5. Confirm only one transaction succeeds when stock is insufficient after the first approval.
6. Confirm stock is never negative and the request is not approved twice.

## Airplane mode on each list

For each resident and official list screen:

1. Load the list while online.
2. Enable airplane mode.
3. Pull to refresh or reopen the screen.
4. Confirm the loading indicator stops.
5. Confirm the screen shows its error state and a retry path without crashing.
6. Disable airplane mode and retry.

Lists include documents, complaints/reports, borrowing, meetings, Ronda, notifications, resident directory, emergency contacts, and Command Center.

## Rotation and Back during forms

For every request form:

1. Enter text into every visible field.
2. Rotate the device while the form is open.
3. Confirm entered values and selected dates/photos remain available.
4. Press Back while editing.
5. Confirm the form closes safely without submitting.
6. Reopen the form and confirm no accidental duplicate request was created.

Forms include document requests, complaints/reports, borrowing, meetings, Ronda, sign-up, and profile editing.

## Logout and login with 2FA

1. Sign in with a test account that has 2FA enabled.
2. Complete the TOTP challenge.
3. Confirm the correct dashboard opens.
4. Log out.
5. Sign in again.
6. Confirm TOTP is required again and invalid codes are rejected.
7. Confirm the valid code completes login without changing role routing.

## Abuse and validation cases

- Attempt to edit a request status as a resident.
- Attempt to edit uid, officialRemarks, or updatedBy as a resident.
- Attempt to read another resident's request.
- Submit empty required fields.
- Submit text with 5,000 characters.
- Submit invalid email and phone values.
- Double-tap every submit button while a request is sending.
- Approve borrowing with insufficient stock.
- Attempt to make stock negative.
- Cancel only a pending resident-owned request.
