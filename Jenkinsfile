pipeline {
    agent any
    options {
        skipDefaultCheckout()
        disableConcurrentBuilds()
        timestamps()
    }
    stages {
        stage('Checkout') {
            steps {
                checkout scm
                script {
                    env.IMAGE_TAG = sh(script: 'git rev-parse --verify HEAD', returnStdout: true).trim()
                    env.APP_ENV = env.BRANCH_NAME in ['test', 'prod'] && !env.CHANGE_ID ? env.BRANCH_NAME : 'test'
                }
            }
        }
        stage('Backend') {
            steps {
                dir('service') { sh 'mvn -B -ntp verify && ./test-mysql.sh' }
            }
        }
        stage('Frontend') {
            steps {
                dir('client') { sh 'npm ci && npm run lint && npm test && npm run build' }
            }
        }
        stage('Validate and build') {
            steps {
                sh '''
                    set +x
                    set -eu
                    export DB_PASSWORD="$(openssl rand -hex 24)"
                    export JWT_SECRET="$(openssl rand -hex 32)"
                    export PRESTALAB_INTEGRATION_KEY="$(openssl rand -hex 32)"
                    export SOPORTELAB_INTEGRATION_KEY="$(openssl rand -hex 32)"
                    docker compose -p "inventlab-$APP_ENV" --env-file ".env.$APP_ENV.example" config --format json | python3 scripts/validate-compose.py "$APP_ENV"
                    docker compose -p "inventlab-$APP_ENV" --env-file ".env.$APP_ENV.example" build
                '''
            }
        }
        stage('Deploy') {
            when {
                expression { env.BRANCH_NAME in ['test', 'prod'] && !env.CHANGE_ID }
            }
            steps {
                script {
                    def expectedSmokeUrl = env.APP_ENV == 'test' ? 'https://labconnect-10c.duckdns.org/test/inventario/' : 'https://labconnect-10c.duckdns.org/inventario/'
                    if (env.INVENTLAB_SMOKE_URL != expectedSmokeUrl) {
                        error('Configure INVENTLAB_SMOKE_URL for the selected environment before deployment')
                    }
                    withCredentials([file(credentialsId: "inventlab-${env.APP_ENV}-env", variable: 'ENV_FILE')]) {
                        sh '''
                            set +x
                            set -eu
                            docker compose -p "inventlab-$APP_ENV" --env-file "$ENV_FILE" config --format json | python3 scripts/validate-compose.py "$APP_ENV"
                            docker compose -p "inventlab-$APP_ENV" --env-file "$ENV_FILE" build
                            docker compose -p "inventlab-$APP_ENV" --env-file "$ENV_FILE" up -d --no-build --wait
                            curl --silent --show-error --fail --max-time 10 --retry 5 "$INVENTLAB_SMOKE_URL" >/dev/null
                            printf 'Environment: %s; SHA: %s\\n' "$APP_ENV" "$IMAGE_TAG"
                        '''
                    }
                }
            }
        }
    }
}
