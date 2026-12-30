# openxpand-sdk-android

Collection of Android SDK modules for OpenXpand.

| Module | Description |
|--------|-------------|
| `openxpand-android-sdk-auth` | Mobile subscriber authentication via OAuth2 + PKCE (RFC 7636) |

---

## openxpand-android-sdk-auth

Android SDK for authenticating mobile subscribers via OAuth2 with PKCE (RFC 7636). It supports multiple subscriber identification methods and lets you choose whether the token exchange is performed from the app or from a backend.

## Requirements

- Android `minSdk 26` (Android 8.0+)
- Kotlin coroutines

## Installation

### 1. Add the JitPack repository

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### 2. Add the dependency

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("com.github.openxpand:openxpand-sdk-android:VERSION")
}
```

Replace `VERSION` with the desired release tag (e.g. `v1.0.0`) or a commit hash.

## Configuration

Create an `OpenXpandConfig` instance with the OAuth2 client data:

```kotlin
import com.openxpand.sdk.OpenXpandConfig

val config = OpenXpandConfig(
    clientId = "my-client-id",
    tenant = "my-tenant",
    redirectUri = "https://my-app.com/callback"
)
```

> **Note:** The SDK does not handle `client_secret`. If the OAuth2 client is confidential,
> the secret must be handled exclusively by the backend that performs the token exchange.

### Optional parameters

| Parameter | Default | Description |
|-----------|---------|-------------|
| `clientSecret` | `""` | Only if the client is confidential and the token exchange runs in code that can safely use the secret. |
| `baseGatewayUrl` | `https://opengw.openxpand.com` | Gateway base; used to document the **POST /token** path (`tokenEndpoint`). The **GET /auth** requests use fixed URLs defined in the SDK (`OpenXpandDefaults`). |
| `scopes` | `setOf(OpenXpandScope.NUMBER_VERIFICATION)` | Non-empty set of OAuth scope strings shared by both authorization methods. |

### Choosing scopes

| Constant | OAuth scope |
|----------|-------------|
| `OpenXpandScope.NUMBER_VERIFICATION` | `dpv:FraudPreventionAndDetection#number-verification` |
| `OpenXpandScope.SIM_SWAP` | `dpv:FraudPreventionAndDetection#sim-swap` |
| `OpenXpandScope.OPENID` | `openid` (optional) |

To request both API permissions, use the following configuration before initializing the SDK.

```kotlin
import com.openxpand.sdk.OpenXpandScope

val combinedConfig = config.copy(
    scopes = setOf(OpenXpandScope.NUMBER_VERIFICATION, OpenXpandScope.SIM_SWAP)
)
val simOnlyConfig = config.copy(scopes = setOf(OpenXpandScope.SIM_SWAP))
```

Pass your chosen configuration to `OpenXpandAuth`. Custom scopes are supported as strings, for example `setOf(OpenXpandScope.NUMBER_VERIFICATION, "custom:read")`. Supply one unencoded token per entry. Empty sets, empty strings and whitespace within entries are rejected.

### Fixed SDK URLs (`OpenXpandDefaults`)

Not configurable from the app:

- **Auth HTTPS (IP + port):** `https://auth.openxpand.com`
- **Auth HTTP (cellular):** `http://opengw.openxpand.com`

### Derived endpoints

- **Auth endpoint (IP + port):** `{BASE_AUTH_HTTPS}/auth/realms/{tenant}/protocol/openid-connect/auth`
- **Cellular auth endpoint:** `{BASE_CELLULAR_HTTP}/auth/realms/{tenant}/protocol/openid-connect/auth`
- **Token endpoint (reference):** `{baseGatewayUrl}/auth/realms/{tenant}/protocol/openid-connect/token` — the code exchange is implemented by your app or backend.

## Initialization

```kotlin
import com.openxpand.sdk.OpenXpandAuth

val auth = OpenXpandAuth(
    context = applicationContext,
    config = config
)
```

## Authentication methods

Both methods send the configured scopes as a single space-separated OAuth2 `scope` parameter. By default they request only Number Verification.

### 1. IP + Port (HTTPS)

Sends an HTTPS request to the auth server. The server identifies the subscriber by the **source IP and port** assigned by the mobile network.

### 2. Cellular (HTTP)

**Forces the request through the cellular network** (even if WiFi is available). The subscriber is identified via the cellular network itself.

---

## Recommended usage: authorization in the SDK, token outside the SDK

The SDK **only** performs the **GET** to the authorization endpoint (IP + port, cellular, or both via `authorize()`). The **POST** to the `/token` endpoint must be implemented by your app or your backend: the SDK **does not** include code-for-token exchange in these authorization-only methods.

### Step 1 — Obtain the authorization code (SDK)

The `authorize*` methods return the code and the PKCE `code_verifier`:

```kotlin
import com.openxpand.sdk.AuthorizationResult

// IP + Port
val authzResult = auth.authorizeViaIpPort()

// Cellular
val authzResult = auth.authorizeViaCellular()

// Try cellular first, fall back to IP + port on failure
val authzResult = auth.authorize()
```

```kotlin
when (authzResult) {
    is AuthorizationResult.Success -> {
        val code = authzResult.authorizationCode
        val codeVerifier = authzResult.codeVerifier
        // Send code + codeVerifier to the backend
    }
    is AuthorizationResult.Error -> {
        val message = authzResult.message
    }
}
```

### Step 2 — Exchange the code for tokens (your code)

From the app (OkHttp, Retrofit, etc.) or from a backend: POST to the token endpoint with `grant_type=authorization_code`, `code`, `client_id`, `redirect_uri`, `code_verifier`, and `client_secret` if applicable.

Example when the exchange is done by a **backend**:

The backend receives `code` and `code_verifier`, and issues the POST to the token endpoint:

```
POST {baseGatewayUrl}/auth/realms/{tenant}/protocol/openid-connect/token
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code={authorization_code}
&client_id={client_id}
&client_secret={client_secret}    ← only the backend knows it
&redirect_uri={redirect_uri}
&code_verifier={code_verifier}
```

### Alternative: full flow in the SDK (not recommended for production)

> **Warning:** The `authenticate*` methods perform the token exchange directly from the device.
> This is convenient for prototyping and testing, but **do not use in production** if your client is
> confidential: a `clientSecret` embedded in an APK can be extracted and abused. For production,
> keep Step 2 in a backend.

If you still choose to use the in-SDK exchange (e.g. public client with PKCE only):

```kotlin
import com.openxpand.sdk.AuthResult

// Try cellular first, fall back to IP + port
val result = auth.authenticate()

// Or pick a specific method:
// val result = auth.authenticateViaIpPort()
// val result = auth.authenticateViaCellular()

when (result) {
    is AuthResult.Success -> {
        val accessToken = result.accessToken
        // Use accessToken to call Number Verification if the token grants access
    }
    is AuthResult.Error -> {
        val message = result.message
    }
}
```

---

### Step 3 — Choose a verification method

Scopes control the authorization request. Calling a method determines which APIs run. You can also pass a token from your backend. The token must grant access to the APIs you call.

#### Number Verification only

`verifyNumber()` sends a single request to check whether the phone number belongs to the authenticated subscriber.

   - `POST https://api.openxpand.com/api/camara/number-verification/v0/verify`
   - Response: `{ "devicePhoneNumberVerified": true | false }`

```kotlin
import com.openxpand.sdk.NumberVerificationResult

when (val result = auth.verifyNumber(accessToken, phoneNumber = "+541198765432")) {
    is NumberVerificationResult.Success -> {
        if (result.verified) {
            // Phone number confirmed — authentication complete
        } else {
            // Number does not match — reject
        }
    }
    NumberVerificationResult.SimSwapped -> { /* Only possible in the combined flow */ }
    is NumberVerificationResult.Error -> {
        val message = result.message
    }
}
```

---

### SIM Swap only

`checkSimSwap()` sends a single POST to `/api/camara/sim-swap/v0/check`. A successful response can indicate either a recent swap or a stable SIM.

```kotlin
import com.openxpand.sdk.SimSwapResult

when (val result = auth.checkSimSwap(accessToken, "+541198765432")) {
    is SimSwapResult.Success -> {
        if (result.swapped) { /* Handle recent SIM change */ }
    }
    is SimSwapResult.Error -> { /* Check failed */ }
}
```

### Combined verification

Use a token with both permissions. SIM Swap runs first. A recent swap returns `SimSwapped` and a failed check returns `Error`. Only a successful response with `swapped = false` triggers Number Verification.

```kotlin
val result = auth.verifyNumberAndSimSwap(accessToken, "+541198765432")
val verified = result is NumberVerificationResult.Success && result.verified
```

## API summary

### `OpenXpandAuth`

#### Authorization only (code + verifier — exchange done by caller)

| Method | Returns | Description |
|--------|---------|-------------|
| `authorize()` | `AuthorizationResult` | Tries cellular first; on failure falls back to IP + port. |
| `authorizeViaIpPort()` | `AuthorizationResult` | Identifies the subscriber by **source IP and port** (HTTPS). |
| `authorizeViaCellular()` | `AuthorizationResult` | Identifies the subscriber via the **cellular network**. Forces the request through cellular (HTTP), even if the device is on WiFi. |

#### Full flow (authorize + token exchange in the device)

> Not recommended for production with confidential clients. See [Alternative: full flow in the SDK](#alternative-full-flow-in-the-sdk-not-recommended-for-production).

| Method | Returns | Description |
|--------|---------|-------------|
| `authenticate()` | `AuthResult` | Tries cellular first; on failure falls back to IP + port. Returns access token. |
| `authenticateViaIpPort()` | `AuthResult` | Full flow via IP + port. |
| `authenticateViaCellular()` | `AuthResult` | Full flow via cellular network. |

### Result types

**`AuthorizationResult`** (authorization step only):
- `Success(authorizationCode: String, codeVerifier: String)`
- `Error(message: String, cause: Throwable?)`

**`AuthResult`** (full flow including token exchange):
- `Success(accessToken: String, tokenType: String, expiresIn: Long, refreshToken: String?)`
- `Error(message: String, cause: Throwable?)`

#### CAMARA verification

| Method | Returns | Description |
|--------|---------|-------------|
| `verifyNumber(accessToken, phoneNumber)` | `NumberVerificationResult` | Calls Number Verification directly. |
| `checkSimSwap(accessToken, phoneNumber)` | `SimSwapResult` | Checks only SIM Swap. |
| `verifyNumberAndSimSwap(accessToken, phoneNumber)` | `NumberVerificationResult` | Checks SIM Swap before Number Verification. |

**`NumberVerificationResult`**:
- `Success(verified: Boolean)` — `verified = true` means the number matches the subscriber
- `SimSwapped` — the combined flow stopped after detecting a recent SIM change.
- `Error(message: String, cause: Throwable?)`

---

## Permissions

The SDK declares the following permissions in its manifest (merged automatically):

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.CHANGE_NETWORK_STATE" />
```

- `INTERNET` — for HTTP/HTTPS requests.
- `ACCESS_NETWORK_STATE` — to detect the network type (WiFi/mobile).
- `CHANGE_NETWORK_STATE` — to force requests through the cellular network.

## Network security

The SDK includes a `network_security_config.xml` that allows cleartext (HTTP) traffic to `*.openxpand.com`, required by the cellular method. This configuration is merged automatically into the app manifest.

## Dependencies

| Library | Version | Usage |
|---------|---------|-------|
| OkHttp | 4.12.0 | HTTP client |
| Kotlin Coroutines Android | 1.7.3 | Async/suspend |
