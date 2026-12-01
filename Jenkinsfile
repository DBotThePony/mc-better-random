pipeline {
    agent {
    	label 'master-jdk21'
    }

    stages {
    	stage('Prepare') {
    		steps {
				sh 'rm -rf build/libs/*'
				sh 'chmod +x gradlew'
			}
    	}

        stage('Build') {
            steps {
                sh 'sh gradlew build'
            }
        }

        stage('Archive') {
        	steps {
        		archiveArtifacts artifacts: 'build/libs/*', fingerprint: true
        	}
        }
    }
}
