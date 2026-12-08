pipeline {
    agent any
    options {
        disableConcurrentBuilds()
        timestamps()
        skipDefaultCheckout(true)
    }
    stages {
        stage('Rama') {
            steps {
                script {
                    def job = env.JOB_NAME
                    if (job != 'inventlab-test' && job != 'inventlab-prod') {
                        error('El job debe llamarse inventlab-test o inventlab-prod')
                    }
                    env.TARGET_ENV = job == 'inventlab-test' ? 'test' : 'prod'
                    env.ENV_FILE_ID = job == 'inventlab-test' ? 'inventlab-test-env' : 'inventlab-prod-env'
                    env.EXPECTED_DB = job == 'inventlab-test' ? 'inventario_test' : 'inventario_db'
                    env.EXPECTED_VITE = job == 'inventlab-test' ? '/test/inventario/' : '/inventario/'
                }
                checkout([
                    $class: 'GitSCM',
                    branches: [[name: "*/${env.TARGET_ENV}"]],
                    userRemoteConfigs: [[url: 'https://github.com/MiguelSP040/inventlab.git']],
                    extensions: [[$class: 'CleanBeforeCheckout']]
                ])
                sh '''
                    set -eu
                    actual=$(git rev-parse HEAD)
                    found=no
                    for ref in "refs/remotes/origin/${TARGET_ENV}" "refs/remotes/origin/origin/${TARGET_ENV}"; do
                        if git rev-parse --verify --quiet "$ref" >/dev/null; then
                            if [ "$actual" = "$(git rev-parse "$ref")" ]; then
                                found=yes
                            fi
                        fi
                    done
                    test "$found" = yes
                '''
            }
        }
        stage('Imagenes') {
            steps {
                withCredentials([file(credentialsId: env.ENV_FILE_ID, variable: 'ENV_FILE')]) {
                    sh '''
                        set -eu
                        set +x
                        field() { grep -m1 "^$1=" "$ENV_FILE" | cut -d= -f2-; }
                        check() { if [ "$(field "$1")" != "$2" ]; then echo "env-mismatch $1"; exit 1; fi; }
                        check APP_ENV "$TARGET_ENV"
                        check DB_URL "jdbc:mysql://mysql:3306/${EXPECTED_DB}"
                        check DB_USER "$EXPECTED_DB"
                        check JWT_ISSUER "inventlab-${TARGET_ENV}"
                        check JWT_AUDIENCE "inventlab-${TARGET_ENV}"
                        check VITE_BASE_PATH "$EXPECTED_VITE"
                        grep -q REPLACE_ME "$ENV_FILE" && exit 1
                        unset APP_ENV IMAGE_TAG VITE_BASE_PATH VITE_API_BASE_URL \
                            DB_URL DB_USER DB_PASSWORD JWT_SECRET JWT_ISSUER JWT_AUDIENCE \
                            PRESTALAB_INTEGRATION_KEY SOPORTELAB_INTEGRATION_KEY \
                            BOOTSTRAP_ADMIN_USERNAME BOOTSTRAP_ADMIN_PASSWORD || true
                        export IMAGE_TAG="$(git rev-parse --short=12 HEAD)"
                        docker compose -p "inventlab-${TARGET_ENV}" --env-file "$ENV_FILE" config --quiet
                        docker compose -p "inventlab-${TARGET_ENV}" --env-file "$ENV_FILE" build
                    '''
                }
            }
        }
        stage('Despliegue') {
            steps {
                withCredentials([file(credentialsId: env.ENV_FILE_ID, variable: 'ENV_FILE')]) {
                    sh '''
                        set -eu
                        set +x
                        unset APP_ENV IMAGE_TAG VITE_BASE_PATH VITE_API_BASE_URL \
                            DB_URL DB_USER DB_PASSWORD JWT_SECRET JWT_ISSUER JWT_AUDIENCE \
                            PRESTALAB_INTEGRATION_KEY SOPORTELAB_INTEGRATION_KEY \
                            BOOTSTRAP_ADMIN_USERNAME BOOTSTRAP_ADMIN_PASSWORD || true
                        export IMAGE_TAG="$(git rev-parse --short=12 HEAD)"
                        docker compose -p "inventlab-${TARGET_ENV}" --env-file "$ENV_FILE" up -d
                        ok=no
                        for i in $(seq 1 36); do
                            web=$(docker compose -p "inventlab-${TARGET_ENV}" ps -q web)
                            api=$(docker compose -p "inventlab-${TARGET_ENV}" ps -q api)
                            wh=$(docker inspect -f "{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}" "$web")
                            ah=$(docker inspect -f "{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}" "$api")
                            if [ "$wh" = healthy ] && [ "$ah" = healthy ]; then ok=yes; break; fi
                            sleep 5
                        done
                        test "$ok" = yes
                        echo "DESPLEGADO ${TARGET_ENV} ${IMAGE_TAG}"
                    '''
                }
            }
        }
    }
}
