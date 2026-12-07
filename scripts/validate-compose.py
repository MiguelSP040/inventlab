import json
import sys


def main():
    if len(sys.argv) != 2 or sys.argv[1] not in ('test', 'prod'):
        raise ValueError('Ambiente inválido')
    environment = sys.argv[1]
    config = json.load(sys.stdin)
    api = config['services']['api']
    web = config['services']['web']
    database = 'inventario_test' if environment == 'test' else 'inventario_db'
    prefix = '/test' if environment == 'test' else ''
    required = [
        api['environment']['DB_URL'] == f'jdbc:mysql://mysql:3306/{database}',
        api['environment']['DB_USER'] == database,
        web['build']['args']['VITE_BASE_PATH'] == f'{prefix}/inventario/',
        web['build']['args']['VITE_API_BASE_URL'] == f'{prefix}/inventario-api/api/v1',
        config['networks']['edge']['name'] == f'labconnect-{environment}-edge',
        config['networks']['database']['name'] == f'labconnect-{environment}-db',
        config['networks']['edge']['external'] is True,
        config['networks']['database']['external'] is True,
        f'inventlab-{environment}-web' in web['networks']['edge']['aliases'],
        f'inventlab-{environment}-api' in api['networks']['edge']['aliases'],
        set(web['networks']) == {'edge'},
        set(api['networks']) == {'edge', 'database'},
        'ports' not in web and 'ports' not in api,
        api['image'].startswith(f'inventlab-{environment}-api:'),
        web['image'].startswith(f'inventlab-{environment}-web:'),
        bool(api['environment']['PRESTALAB_INTEGRATION_KEY']),
        bool(api['environment']['SOPORTELAB_INTEGRATION_KEY']),
        api['environment']['PRESTALAB_INTEGRATION_KEY'] != api['environment']['SOPORTELAB_INTEGRATION_KEY'],
    ]
    if not all(required):
        raise ValueError('La configuración no coincide con el ambiente solicitado')
    print(f'Configuración {environment} validada')


if __name__ == '__main__':
    try:
        main()
    except (ValueError, KeyError, TypeError, json.JSONDecodeError):
        print('Configuración Compose inválida', file=sys.stderr)
        sys.exit(1)
