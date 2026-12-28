# Boundless Atlas (가칭)

[Map Atlases](https://modrinth.com/mod/map-atlases)의 지도책을 한계 없는 개인 지도로 바꾸는 애드온입니다. Minecraft 1.21.1 NeoForge용입니다.

![지도 화면](docs/atlas.png)

## 할 수 있는 것

- **개인 지도**: 탐험한 곳은 지도책을 든 사람의 지도에만 그려집니다. 자동으로 공유되지 않습니다.
- **자유로운 배율**: 처음에 배율을 정하지 않습니다. 언제든 휠로 가까이, 멀리 볼 수 있고 픽셀은 항상 또렷합니다.
- **장수 제한 없음**: 지도는 월드 폴더에 저장되며 세계 끝까지 넓힐 수 있습니다.
- **종이로 넓히기**: 새 구역(16x16청크)을 그릴 때 종이 한 장을 씁니다. 처음 네 구역은 무료입니다.
- **자르기와 베끼기**: 원하는 구역을 청크 단위로 골라 지도 조각 아이템으로 만들어 남에게 줄 수 있습니다.
- **퍼즐처럼 합치기**: 지도 맞춤대에서 조각을 끌어다 이어지는 자리에 맞춥니다.
- **벽에 크게 걸기**: 지도 조각을 벽에 걸고 최대 16블록까지 키울 수 있습니다.
- **손그림 지도**: 다른 모드 없이도 지도를 손그림으로 볼 수 있습니다. [Antique Atlas](https://www.curseforge.com/minecraft/mc-mods/antique-atlas)(NeoForge 1.21.1용)가 설치되어 있으면 그 모드의 그림으로 바뀝니다.

![기본 손그림](docs/drawn.png)
![Antique Atlas가 있을 때](docs/drawn_antique_atlas.png)
![지도 맞춤대](docs/puzzle.png)
![벽 지도](docs/wall.png)

## 조작

| 하고 싶은 것 | 방법 |
| --- | --- |
| 지도 열기 | 지도책 우클릭 또는 M |
| 움직이기, 배율 | 끌기, 휠 |
| 표시 남기기 | 지도에서 우클릭 (Shift+휠로 색 바꾸기) |
| 조각 만들기 | "구역 고르기" 후 끌어서 고르고 "잘라내기" 또는 "베끼기" |
| 조각 보기 | 지도 조각 우클릭 |
| 조각을 지도책에 붙이기 | 웅크리고 지도 조각 우클릭 |
| 조각 맞추기 | 지도 맞춤대 우클릭 |
| 벽에 걸기 | 지도 조각을 들고 벽에 우클릭 |
| 벽 지도 크기 | 우클릭하면 크게, 웅크리고 우클릭하면 작게 |
| 지도책끼리 합치기 | 지도 제작대에 지도책 두 권 |

지도 맞춤대는 위에서부터 종이/가위/종이, 판자 세 개, 판자 세 개로 만듭니다.

## 설치

서버와 클라이언트 모두에 설치합니다.

- 필수: NeoForge 21.1 이상, Map Atlases 7.0 이상, Moonlight Lib
- 선택: Antique Atlas 8.0.1과 UnionLib 12.0.18 이상 (모두 NeoForge용)

Antique Atlas 8.0.1은 원래 UnionLib 12.1 이상에서 실행되지 않습니다. 이 모드가 함께 있으면 최신 UnionLib(13.3에서 확인)에서도 실행됩니다. 두 모드의 파일은 바꾸지 않으며, UnionLib을 예전 버전으로 되돌릴 필요가 없습니다.

종이 소모량, 무료 구역 수, 그리는 범위, 벽 지도 크기 등은 `boundless_atlas-common.toml`에서, 미니맵은 `boundless_atlas-client.toml`에서 바꿉니다.

## 빌드

Java 21에서 `gradle build`를 실행하면 `build/release`에 jar가 생깁니다. `build/libs`의 `inner` jar는 그 안에 들어가는 부품이므로 따로 설치하지 않습니다.

자동 테스트는 Map Atlases 등의 jar를 한 폴더에 모은 뒤 `gradle runGameTestServer -PtestMods=<폴더>`로 실행합니다. 완성된 jar를 시험하려면 그 jar와 다른 모드의 jar를 `run/gametest/mods`에 넣고 `-Ppackaged`를 붙입니다.

## 라이선스

GPL-3.0-only. Map Atlases(GPL-3)와 연결되기 때문입니다. Antique Atlas의 그림은 이 모드에 들어 있지 않으며, 설치된 모드에서 읽습니다.
