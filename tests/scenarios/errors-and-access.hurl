# Cookie store is disabled. Each actor's cookies and CSRF tokens are explicit.
GET {{base_url}}/auth/csrf
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"

[Captures]
owner_csrf: jsonpath "$.token"
owner_csrf_cookie: cookie "XSRF-TOKEN"

POST {{base_url}}/accounts
Cookie: XSRF-TOKEN={{owner_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{owner_csrf}}
{"loginId":"{{organizer_id}}","password":"{{password}}","displayName":"owner"}
HTTP 201
[Asserts]
header "Cache-Control" == "no-store"


POST {{base_url}}/auth/login
Cookie: XSRF-TOKEN={{owner_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{owner_csrf}}
{"loginId":"{{organizer_id}}","password":"{{password}}"}
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"

[Captures]
owner_auth: cookie "auth_token"

GET {{base_url}}/auth/csrf
Cookie: auth_token={{owner_auth}}
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"
[Captures]
owner_csrf: jsonpath "$.token"
owner_csrf_cookie: cookie "XSRF-TOKEN"

GET {{base_url}}/auth/csrf
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"

[Captures]
player_csrf: jsonpath "$.token"
player_csrf_cookie: cookie "XSRF-TOKEN"

POST {{base_url}}/accounts
Cookie: XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
{"loginId":"{{participant_id}}","password":"{{password}}","displayName":"player"}
HTTP 201
[Asserts]
header "Cache-Control" == "no-store"


POST {{base_url}}/auth/login
Cookie: XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
{"loginId":"{{participant_id}}","password":"{{password}}"}
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"

[Captures]
player_auth: cookie "auth_token"

GET {{base_url}}/auth/csrf
Cookie: auth_token={{player_auth}}
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"
[Captures]
player_csrf: jsonpath "$.token"
player_csrf_cookie: cookie "XSRF-TOKEN"

POST {{base_url}}/recruitments
Cookie: auth_token={{owner_auth}}; XSRF-TOKEN={{owner_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{owner_csrf}}
{"game":"VALORANT","title":"Scenario","description":"Line one\nLine two","startsAt":"{{starts_at}}","capacity":1,"meetingInfo":"meeting secret"}
HTTP 201
[Asserts]
header "Cache-Control" == "no-store"
jsonpath "$.participantCount" == 0
jsonpath "$.meetingInfo" not exists
[Captures]
recruitment_id: jsonpath "$.id"

GET {{base_url}}/recruitments/{{recruitment_id}}/meeting-info
HTTP 401
[Asserts]
header "Cache-Control" == "no-store"


GET {{base_url}}/recruitments/{{recruitment_id}}/meeting-info
Cookie: auth_token={{player_auth}}; XSRF-TOKEN={{player_csrf_cookie}}
HTTP 403
[Asserts]
header "Cache-Control" == "no-store"


POST {{base_url}}/recruitments/{{recruitment_id}}/close
Cookie: auth_token={{player_auth}}; XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
HTTP 403
[Asserts]
header "Cache-Control" == "no-store"
jsonpath "$.code" == "NOT_OWNER"

POST {{base_url}}/recruitments/{{recruitment_id}}/participations/me
Cookie: auth_token={{owner_auth}}; XSRF-TOKEN={{owner_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{owner_csrf}}
HTTP 409
[Asserts]
header "Cache-Control" == "no-store"
jsonpath "$.code" == "OWN_RECRUITMENT"

POST {{base_url}}/recruitments/{{recruitment_id}}/participations/me
Cookie: auth_token={{player_auth}}; XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
HTTP 201
[Asserts]
header "Cache-Control" == "no-store"


POST {{base_url}}/recruitments/{{recruitment_id}}/participations/me
Cookie: auth_token={{player_auth}}; XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
HTTP 409
[Asserts]
header "Cache-Control" == "no-store"
jsonpath "$.code" == "ALREADY_PARTICIPATING"

POST {{base_url}}/recruitments/{{recruitment_id}}/participations/me/cancel
Cookie: auth_token={{player_auth}}; XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"


POST {{base_url}}/recruitments/{{recruitment_id}}/close
Cookie: auth_token={{owner_auth}}; XSRF-TOKEN={{owner_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{owner_csrf}}
HTTP 200
[Asserts]
header "Cache-Control" == "no-store"


POST {{base_url}}/recruitments/{{recruitment_id}}/participations/me
Cookie: auth_token={{player_auth}}; XSRF-TOKEN={{player_csrf_cookie}}
Content-Type: application/json
X-XSRF-TOKEN: {{player_csrf}}
HTTP 409
[Asserts]
header "Cache-Control" == "no-store"
jsonpath "$.code" == "RECRUITMENT_CLOSED"

GET {{base_url}}/recruitments/00000000-0000-0000-0000-000000000001
HTTP 404
[Asserts]
header "Cache-Control" == "no-store"


GET {{base_url}}/recruitments?game=UNKNOWN
HTTP 400
[Asserts]
header "Cache-Control" == "no-store"
