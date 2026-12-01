pipeline {
    agent {
    	label 'master-jdk25'
    }

    stages {
        stage('Build') {
            steps {
                sh 'rm -rf build/libs/*'
                sh 'chmod +x gradlew'
                sh 'sh gradlew build'
                archiveArtifacts artifacts: '**/target/*.jar', fingerprint: true
            }
        }
    }
}
