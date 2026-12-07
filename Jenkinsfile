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
                    set -eu
                    docker compose -p "inventlab-$APP_ENV" --env-file .env.example config --quiet
                    docker compose -p "inventlab-$APP_ENV" --env-file .env.example build
                '''
            }
        }
        stage('Deploy') {
            when {
                expression { env.BRANCH_NAME in ['test', 'prod'] && !env.CHANGE_ID }
            }
            steps {
                script {
                    if (!env.INVENTLAB_SMOKE_URL?.startsWith('https://')) {
                        error('Configure an HTTPS INVENTLAB_SMOKE_URL on the trusted job before deployment')
                    }
                    withCredentials([file(credentialsId: "inventlab-${env.APP_ENV}-env", variable: 'ENV_FILE')]) {
                        sh '''
                            set +x
                            set -eu
                            docker compose -p "inventlab-$APP_ENV" --env-file "$ENV_FILE" config --quiet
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
