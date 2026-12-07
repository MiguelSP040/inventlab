#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
db_name="inventlab-test-$(openssl rand -hex 8)"
db_password="$(openssl rand -hex 24)"
root_password="$(openssl rand -hex 24)"
admin_password="$(openssl rand -hex 18)"
jwt_secret="$(openssl rand -hex 32)"
api_pid=''
cleanup() {
    if [ -n "$api_pid" ]; then kill "$api_pid" 2>/dev/null || true; wait "$api_pid" 2>/dev/null || true; fi
    docker stop "$db_name" >/dev/null 2>&1 || true
}
trap cleanup EXIT
docker run --rm -d --name "$db_name" -e MYSQL_ROOT_PASSWORD="$root_password" -e MYSQL_DATABASE=inventlab -e MYSQL_USER=inventlab -e MYSQL_PASSWORD="$db_password" -p 127.0.0.1::3306 mysql:8.0 >/dev/null
for i in $(seq 1 60); do
    if docker exec "$db_name" mysqladmin ping -h 127.0.0.1 --silent >/dev/null 2>&1; then break; fi
    sleep 1
done
db_port="$(docker port "$db_name" 3306/tcp | sed 's/.*://')"
api_port="$(python3 -c 'import socket; s=socket.socket(); s.bind(("127.0.0.1",0)); print(s.getsockname()[1]); s.close()')"
DB_URL="jdbc:mysql://127.0.0.1:${db_port}/inventlab" DB_USER=inventlab DB_PASSWORD="$db_password" JWT_SECRET="$jwt_secret" JWT_ISSUER=inventlab-test JWT_AUDIENCE=inventlab-test BOOTSTRAP_ADMIN_USERNAME=testadmin BOOTSTRAP_ADMIN_PASSWORD="$admin_password" java -jar target/inventlab-0.1.0-SNAPSHOT.jar --server.address=127.0.0.1 --server.port="$api_port" >/dev/null 2>&1 &
api_pid=$!
INVENTLAB_TEST_PASSWORD="$admin_password" INVENTLAB_TEST_PORT="$api_port" python3 - <<'PY'
import json
import os
import time
import urllib.error
import urllib.request

base = 'http://127.0.0.1:' + os.environ['INVENTLAB_TEST_PORT'] + '/api/v1'
password = os.environ['INVENTLAB_TEST_PASSWORD']

def call(path, data=None, token=None, method=None):
    headers = {'Content-Type': 'application/json'}
    if token:
        headers['Authorization'] = 'Bearer ' + token
    request = urllib.request.Request(base + path, data=json.dumps(data).encode() if data is not None else None, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=3) as response:
            body = response.read()
            return response.status, json.loads(body) if body else None
    except urllib.error.HTTPError as error:
        return error.code, None
    except urllib.error.URLError:
        return 0, None

for attempt in range(60):
    status, result = call('/auth/login', {'username': 'testadmin', 'password': password})
    if status == 200:
        break
    time.sleep(1)
assert status == 200, 'Backend did not become ready'
admin = result['accessToken']
admin_id = result['user']['id']
assert call('/auth/me')[0] == 401
assert call('/auth/login', {'username': 'testadmin', 'password': 'incorrect'})[0] == 401
assert call('/users/' + str(admin_id) + '/status', {'active': False}, admin, 'PATCH')[0] == 409
status, operator = call('/users', {'username': 'operator', 'password': password, 'role': 'ALMACENISTA'}, admin)
assert status == 201 and 'passwordHash' not in operator
status, result = call('/auth/login', {'username': 'operator', 'password': password})
assert status == 200
operator_token = result['accessToken']
assert call('/users', token=operator_token)[0] == 403
status, category = call('/categories', {'name': 'Electrónica'}, admin)
assert status == 201
assert call('/categories', {'name': 'Electrónica'}, admin)[0] == 409
status, laboratory = call('/laboratories', {'name': 'Laboratorio A', 'location': 'Edificio A'}, admin)
assert status == 201
status, destination = call('/laboratories', {'name': 'Laboratorio B', 'location': 'Edificio B'}, admin)
assert status == 201
payload = {'code': 'EQ-001', 'name': 'Multímetro', 'categoryId': category['id'], 'laboratoryId': laboratory['id']}
assert call('/equipment', payload, operator_token)[0] == 403
status, equipment = call('/equipment', payload, admin)
assert status == 201 and equipment['status'] == 'AVAILABLE'
assert call('/equipment', payload, admin)[0] == 409
item = '/equipment/' + str(equipment['id'])
status, moved = call(item + '/location', {'laboratoryId': destination['id']}, operator_token, 'PATCH')
assert status == 200 and moved['laboratoryId'] == destination['id']
status, _ = call(item, {'code': 'OTHER'}, admin, 'PATCH')
assert status == 400, f'Expected 400 when changing equipment code; got {status}'
assert call(item, token=admin, method='DELETE')[0] == 204
status, retired = call(item, token=operator_token)
assert status == 200 and retired['status'] == 'RETIRED'
assert call('/users/' + str(operator['id']) + '/status', {'active': False}, admin, 'PATCH')[0] == 200
assert call('/auth/me', token=operator_token)[0] == 401
print('MySQL 8: authentication, permissions, catalogs, equipment and retirement verified.')
PY
