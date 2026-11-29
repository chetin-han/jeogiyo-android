# 저기요 안드로이드 앱

- 화면: 웹앱(https://chetin-han.github.io/Move-Please-NoCall-App/)을 크롬으로 전체 화면에 띄움 (Trusted Web Activity)
- 알림: Firebase Cloud Messaging으로 앱이 직접 받음. 이동·사고 요청은 전화처럼 확인할 때까지 울림
- 빌드: main에 올리면 GitHub Actions가 서명된 APK를 만들어 Releases에 올림 (비밀값 4개 필요, .github/workflows/build.yml 참고)
