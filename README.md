# 주차 위치 (Parking Finder)

차량 블루투스가 끊기면 주차 위치를 자동으로 저장하는 앱입니다.

## 이 저장소에 있는 것

| 폴더 | 설명 |
| --- | --- |
| `/` (루트 파일들) | **PWA 웹앱** — 지도 보기, 수동 저장, 좌표 직접 입력, 주차 기록 확인 |
| `android/` | **안드로이드 네이티브 앱** — 백그라운드 자동 저장을 실제로 수행 |

## 왜 두 가지로 나뉘나요?

솔직히 정리하면 이렇습니다.

- **웹앱(PWA)만으로는 백그라운드 블루투스 끊김 감지가 안 됩니다.** 브라우저는 페이지가 닫히면 블루투스를 감시할 수 없고, 서비스 워커는 블루투스 이벤트를 받을 수 없습니다.
- 그래서 실제 자동 저장은 `android/`의 네이티브 앱이 담당합니다. 차량 블루투스 연결 해제 브로드캐스트를 받으면 위치를 한 번만 확인해 저장하고 바로 종료합니다.
- 웹앱은 지도에서 주차 위치를 보고, 수동으로 저장하고, 기록을 확인하는 용도입니다.

## 동작 방식 (안드로이드 앱)

1. 앱에서 차량 블루투스 기기를 선택합니다 (페어링된 기기 목록에서 선택).
2. 시동을 끄고 차에서 내리면 차량 블루투스 연결이 끊깁니다.
3. 시스템이 `BluetoothReceiver`를 깨우고, 선택한 기기가 맞으면 `ParkingService`가 실행됩니다.
4. 서비스는 마지막으로 알려진 위치(5분 이내)가 있으면 그것을 쓰고, 없으면 절전형 정확도로 위치를 한 번만 요청합니다.
5. 위도·경도·시간을 기기에 저장하고 알림을 띄운 뒤 즉시 종료합니다.

**배터리:** 평소에는 아무것도 실행되지 않습니다. 위치 요청은 연결이 끊길 때 한 번뿐이고, 폴링(주기적 확인)은 하지 않습니다.

**배터리 최적화 예외:** 백그라운드 작업을 시스템이 종료하지 않도록, 앱 안의 "배터리 최적화 예외 설정" 버튼이 시스템 설정 화면을 열어줍니다. 사용자가 직접 허용해야 합니다.

**한계:** 휴대폰 전원이 완전히 꺼져 있으면 어떤 앱도 위치를 저장할 수 없습니다. 화면이 꺼져 있거나 앱이 닫혀 있는 상태에서는 저장됩니다.

## PWA 웹앱 사용법

GitHub Pages로 배포하면 https://Kimtaeyoun0917.github.io/parking-app/ 에서 열립니다.

- **지금 이곳에 주차 저장**: 현재 GPS 위치를 저장합니다.
- **수동 입력**: 위도·경도를 직접 입력해 저장하거나, 저장된 좌표를 확인합니다.
- **주차 기록**: 지난 주차 위치 목록. 눌러서 지도에서 봅니다.
- **좌표 복사 / 길찾기**: 저장된 위치를 구글 지도로 길찾기 할 수 있습니다.
- **차량 블루투스**: 기기를 선택해 둘 수 있습니다 (웹에서는 페이지를 열어둔 동안만 확인 가능).
- **앱 설치**: 브라우저 메뉴의 "홈 화면에 추가"로 설치하면 오프라인에서도 저장된 위치와 기록을 볼 수 있습니다 (지도 타일은 네트워크가 필요합니다).

지도는 OpenStreetMap을 사용합니다 (API 키 불필요). 구글 지도로 바꾸려면 `app.js`의 타일 레이어 부분을 Google Maps JavaScript API로 교체하면 됩니다.

## 안드로이드 앱 빌드 방법

1. Android Studio에서 `android/` 폴더를 엽니다.
2. Gradle 동기화가 끝나면 USB로 휴대폰을 연결하거나 에뮬레이터를 실행합니다.
3. Run 버튼으로 설치합니다. (minSdk 26, targetSdk 34)
4. 앱에서 위치·블루투스·알림 권한을 허용하고, 차량 블루투스를 선택한 뒤, 배터리 최적화 예외를 설정합니다.

위치는 기기 안에만 저장되며 서버로 전송되지 않습니다.

## GitHub Pages 배포

저장소 Settings → Pages → Branch를 `main`, 폴더를 `/ (root)`로 설정하면 루트의 PWA가 배포됩니다.

## 파일 구성

```
index.html, styles.css, app.js, manifest.webmanifest, sw.js
icon.svg, icon-maskable.svg
android/
  settings.gradle, build.gradle, gradle.properties
  gradle/wrapper/gradle-wrapper.properties
  app/build.gradle
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/parkingfinder/
    MainActivity.kt, ParkingService.kt, BluetoothReceiver.kt, ParkingStore.kt
  app/src/main/res/values/strings.xml
  app/src/main/res/layout/activity_main.xml
```
