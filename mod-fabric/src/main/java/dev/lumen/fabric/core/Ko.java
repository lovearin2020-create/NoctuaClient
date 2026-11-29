package dev.lumen.fabric.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Korean for the descriptions. Names of mods and of their settings stay in English; only the sentence that says what
 * a mod does is translated. The table is keyed by the English sentence, so a description without an entry simply
 * stays in English. The same file serves every game version.
 */
public final class Ko {
    private Ko() {}
    private static final Map<String, String> T = new HashMap<String, String>();
    private static void t(String en, String ko) { T.put(en, ko); }

    /** The description to show: Korean when the client is set to it and there is one, the English otherwise. */
    public static String of(String en) {
        if (en == null || !Client.language.is("한국어")) return en;
        String ko = T.get(en);
        return ko == null ? en : ko;
    }
    /** For tests: whether a sentence has a translation. */
    public static boolean has(String en) { return T.containsKey(en); }

    static {
        t("1.7 block hitting and item swings.", "1.7 방식의 블록 히트와 아이템 휘두르기 모션.");
        t("Old-style held item: no cooldown dip or re-equip bob.", "구버전처럼 든 아이템이 쿨다운 때 내려가거나 바꿀 때 출렁이지 않습니다.");
        t("Dropped items as single flat sprites (faster).", "떨어진 아이템을 납작한 그림 한 장으로 그립니다(더 가볍습니다).");
        t("Armor and durability.", "갑옷과 내구도.");
        t("Shows your armor and its durability.", "착용한 갑옷과 내구도를 보여 줍니다.");
        t("Says gg when a game ends.", "게임이 끝나면 gg를 자동으로 칩니다.");
        t("Runs /tip all on a timer.", "일정 시간마다 /tip all을 실행합니다.");
        t("Runs /tip all on a timer (Hypixel only).", "일정 시간마다 /tip all을 실행합니다(하이픽셀 전용).");
        t("Blocks left of the type you are holding.", "들고 있는 블록이 몇 개 남았는지 보여 줍니다.");
        t("Custom block outline and fill.", "바라보는 블록의 테두리와 채움 색을 바꿉니다.");
        t("Bow draw strength next to the crosshair.", "활을 당긴 정도를 조준점 옆에 보여 줍니다.");
        t("Left and right clicks per second.", "초당 좌클릭·우클릭 횟수.");
        t("Shows your clicks per second.", "초당 클릭 횟수를 보여 줍니다.");
        t("Clear background, longer history, stacked duplicates, right click copy.", "채팅 배경 제거, 더 긴 기록, 같은 메시지 묶기, 우클릭 복사.");
        t("Hides your own potion particles in first person.", "1인칭에서 내 포션 입자를 숨깁니다.");
        t("Your local time.", "현재 시각.");
        t("Shows the real-world time.", "실제 시각을 보여 줍니다.");
        t("Bed Wars: beds in their team's colour.", "배드워즈: 침대를 팀 색으로 표시합니다.");
        t("Hits landed in a row.", "연속으로 맞힌 횟수.");
        t("Counts hits you land in a row.", "연속으로 맞힌 횟수를 셉니다.");
        t("Ender pearl cooldown timer.", "엔더 진주 쿨다운 타이머.");
        t("Position and facing direction.", "좌표와 바라보는 방향.");
        t("Shows your position in the world.", "현재 좌표를 보여 줍니다.");
        t("Recovers from in-game crashes.", "게임 중 충돌이 나도 꺼지지 않고 복구합니다.");
        t("Custom crosshair.", "조준점을 원하는 모양으로 바꿉니다.");
        t("Replaces the crosshair with a custom one.", "조준점을 원하는 모양으로 바꿉니다.");
        t("Compass bar.", "나침반 바.");
        t("Frames per second.", "초당 프레임 수.");
        t("Shows your frames per second.", "초당 프레임 수를 보여 줍니다.");
        t("Maximum brightness.", "화면을 최대 밝기로 만듭니다.");
        t("PvP pack letters for chat and HUD.", "채팅과 HUD에 PvP 팩 글꼴을 씁니다.");
        t("Bed Wars: darkens blocks on the highest layer you can build on.", "배드워즈: 블록을 놓을 수 있는 가장 높은 층의 블록을 어둡게 표시합니다.");
        t("Hides the boss health bar.", "보스 체력 바를 숨깁니다.");
        t("Color of the tint on damaged entities.", "맞은 대상에 입혀지는 색을 바꿉니다.");
        t("Styled entity hitboxes (like F3+B).", "히트박스를 꾸며서 보여 줍니다(F3+B와 같은 것).");
        t("Your inventory on screen.", "인벤토리를 화면에 띄웁니다.");
        t("Shows your inventory on screen.", "인벤토리를 화면에 띄웁니다.");
        t("Counts an item in your inventory.", "인벤토리에 있는 아이템 개수를 셉니다.");
        t("Counts key PvP items in your inventory.", "인벤토리에 있는 주요 PvP 아이템 개수를 셉니다.");
        t("Dropped items lie flat on the ground.", "떨어진 아이템이 바닥에 눕습니다.");
        t("Movement keys and mouse buttons.", "이동 키와 마우스 버튼 입력.");
        t("Shows your movement keys and mouse buttons.", "이동 키와 마우스 버튼 입력을 보여 줍니다.");
        t("Type Hangul without the Windows IME. The language key is set in Settings.", "윈도우 입력기 없이 한글을 입력합니다. 한/영 전환 키는 Settings에서 정합니다.");
        t("Hypixel: a player's level above their name (network, Bed Wars or SkyWars).", "하이픽셀: 이름표 위에 레벨을 띄웁니다(네트워크, 배드워즈, 스카이워즈 중 선택).");
        t("Lowers the fire overlay.", "불 붙었을 때 화면을 가리는 불꽃을 낮춥니다.");
        t("Animated Noctua title screen.", "움직이는 Noctua 타이틀 화면.");
        t("Memory used by the game.", "게임이 쓰는 메모리.");
        t("Shows how much memory the game is using.", "게임이 쓰는 메모리 양을 보여 줍니다.");
        t("Shares duplicate model data, frees memory.", "중복된 모델 데이터를 공유해 메모리를 줄입니다.");
        t("Frees memory when you leave a world.", "월드를 나갈 때 메모리를 비웁니다.");
        t("Blurs the game behind open menus.", "메뉴를 열면 뒤의 게임 화면을 흐리게 합니다.");
        t("Blurs the game behind the Noctua menu.", "Noctua 메뉴 뒤의 게임 화면을 흐리게 합니다.");
        t("Blends frames together. Needs OptiFine Fast Render off.", "프레임을 겹쳐 잔상을 만듭니다. OptiFine의 Fast Render를 꺼야 합니다.");
        t("Blends frames together.", "프레임을 겹쳐 잔상을 만듭니다.");
        t("Hides your name on your own screen (streams, clips).", "내 화면에서 내 닉네임을 가립니다(방송·클립용).");
        t("No camera shake on damage.", "맞았을 때 화면이 흔들리지 않습니다.");
        t("Your nametag in third person, with optional custom text.", "3인칭에서 내 이름표를 보여 줍니다. 문구를 바꿀 수도 있습니다.");
        t("Shows your active resource pack.", "사용 중인 리소스 팩을 보여 줍니다.");
        t("More crit and sharpness particles on hit.", "타격 시 크리티컬·날카로움 입자를 더 많이 냅니다.");
        t("Render-distance culling and other FPS tweaks.", "보이지 않는 것을 그리지 않는 등 FPS를 올리는 조정.");
        t("Your latency to the server.", "서버와의 지연 시간(핑).");
        t("Healing items left.", "남은 회복 아이템 수.");
        t("Active effects and durations.", "걸려 있는 효과와 남은 시간.");
        t("Lists your active effects and their time left.", "걸려 있는 효과와 남은 시간을 보여 줍니다.");
        t("Press the Quick Play key to pick a Hypixel game (key is set in Settings).", "Quick Play 키를 눌러 하이픽셀 게임을 고릅니다(키는 Settings에서 정합니다).");
        t("Distance of your last hit.", "마지막 타격의 거리.");
        t("Shows the distance of your last hit.", "마지막 타격의 거리를 보여 줍니다.");
        t("Iron, gold, diamonds, emeralds: carried + in chests.", "철·금·다이아·에메랄드: 가진 것과 상자에 넣은 것.");
        t("Bed Wars: time until the next diamond and emerald.", "배드워즈: 다음 다이아와 에메랄드가 나올 때까지 남은 시간.");
        t("Your hidden food saturation.", "숨겨진 포만감(포화도) 수치.");
        t("Restyle, resize or hide the sidebar.", "사이드바의 모양과 크기를 바꾸거나 숨깁니다.");
        t("Open, copy or delete a screenshot from chat.", "스크린샷을 채팅에서 바로 열고, 복사하고, 지웁니다.");
        t("Scroll long tooltips (SHIFT = sideways).", "긴 툴팁을 스크롤합니다(SHIFT = 좌우).");
        t("The server you are on.", "접속한 서버 주소.");
        t("Shows the server you are playing on.", "접속한 서버 주소를 보여 줍니다.");
        t("Kills, finals, beds, wins and game time this session.", "이번 접속 동안의 킬, 파이널, 침대, 승리와 플레이 시간.");
        t("Horizontal speed in blocks per second.", "수평 이동 속도(초당 블록).");
        t("Shows your horizontal speed in blocks per second.", "수평 이동 속도를 초당 블록으로 보여 줍니다.");
        t("Limits sprint, speed and bow FOV changes.", "달리기·신속·활 때문에 시야각이 바뀌는 것을 줄입니다.");
        t("Bed Wars: stats and tags of the players in your game.", "배드워즈: 같은 게임에 있는 유저들의 스탯과 태그.");
        t("Countdown above primed TNT.", "불붙은 TNT 위에 남은 시간을 띄웁니다.");
        t("Ping numbers and cleaner tab list.", "탭 목록에 핑 숫자를 넣고 깔끔하게 정리합니다.");
        t("The player you are fighting. Off on Hypixel (not allowed there).", "싸우고 있는 상대의 정보. 하이픽셀에서는 꺼집니다(허용되지 않음).");
        t("Bed Wars: the upgrades and traps your team has bought.", "배드워즈: 우리 팀이 산 업그레이드와 함정.");
        t("Client-side time of day.", "내 화면에서만 시간대(낮·밤)를 바꿉니다.");
        t("Resize or hide big on-screen titles.", "화면 중앙에 뜨는 큰 글자의 크기를 바꾸거나 숨깁니다.");
        t("Tap sneak to stay sneaking.", "웅크리기 키를 한 번 누르면 계속 웅크립니다.");
        t("Always sprint.", "항상 달립니다.");
        t("Keeps you sprinting without holding the key.", "키를 누르고 있지 않아도 계속 달립니다.");
        t("More vivid colours. Needs OptiFine Fast Render off.", "색을 더 선명하게 만듭니다. OptiFine의 Fast Render를 꺼야 합니다.");
        t("More vivid colours.", "색을 더 선명하게 만듭니다.");
        t("Hold the zoom key to zoom (set the key in Settings).", "줌 키를 누르고 있는 동안 확대합니다(키는 Settings에서 정합니다).");
    }
}
