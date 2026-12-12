# SpotMate
Android Studio에서 이 폴더를 열고 Gradle Sync 후 실행합니다. 기존 프로젝트의 SDK 37 / AGP 9.5.2 설정을 유지했습니다.
Google Maps SDK 키는 사용자 Gradle 설정 파일 (Windows: %USERPROFILE%\.gradle\gradle.properties)에 MAPS_API_KEY=본인키 를 추가하세요. Maps SDK for Android 활성화 필요. 지도는 인터넷 필요, 스팟/반응은 SQLite 로컬 저장입니다.
지도 선택은 5km 이내이며 위치 오차도 반영합니다. 위치 권한 거부, 오래된 위치, 정확도 부족 시 등록을 차단합니다. 에뮬레이터 Extended Controls > Location에서 테스트 위치를 지정할 수 있습니다. 장소명은 좌표 표시이며 장소 검색 API는 사용하지 않습니다.
등록/상세는 투명 Activity로 메인 지도 위에 겹쳐 표시합니다. 소셜은 로컬 목록이며 실제 친구 공유/알림은 없습니다.
검증: XML 파싱 및 Java R.id, drawable 참조 검사. Gradle 실행 시 배포 서버 DNS 오류로 컴파일 및 실행 검증 불가.
