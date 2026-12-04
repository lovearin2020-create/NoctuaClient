package dev.lumen.core;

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

    private static final java.util.List<Object[]> RULES = new java.util.ArrayList<Object[]>();
    private static void r(String hint, String shape, String ko) { RULES.add(new Object[]{hint, java.util.regex.Pattern.compile(shape, java.util.regex.Pattern.DOTALL), ko}); }
    private static final Map<String, String> SEEN = new HashMap<String, String>();
    /** The colour codes and the client's tag that a chat line starts with; they are kept as they are. */
    private static final java.util.regex.Pattern LEAD = java.util.regex.Pattern.compile("^((?:\u00a7.|\\[|\\]|Noctua|\\s)*)(.*)$", java.util.regex.Pattern.DOTALL);

    /**
     * Any sentence the client shows (a hint, a notice, a chat line of its own): Korean when the client is set to it
     * and the sentence is known, itself otherwise. Labels, names and numbers are not in the table, so they pass through.
     */
    public static String ui(String s) {
        if (s == null || Client.language.index != 1 || s.length() < 2) return s;
        String hit = T.get(s);
        if (hit != null) return hit;
        synchronized (SEEN) {
            if (s.length() < 6) return s;
            hit = SEEN.get(s);
            if (hit != null) return hit;
            hit = work(s);
            if (SEEN.size() > 1500) SEEN.clear();
            SEEN.put(s, hit);
            return hit;
        }
    }

    private static String work(String s) {
        if (s.indexOf(' ') < 0) return s;
        java.util.regex.Matcher lead = LEAD.matcher(s);
        String head = "", body = s;
        if (lead.matches()) { head = lead.group(1); body = lead.group(2); }
        String exact = T.get(body);
        if (exact != null) return head + exact;
        for (Object[] rule : RULES) {
            if (!body.contains((String) rule[0])) continue;
            java.util.regex.Matcher m = ((java.util.regex.Pattern) rule[1]).matcher(body);
            if (m.matches()) return head + m.replaceFirst((String) rule[2]);
        }
        return s;
    }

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
        t("Fast Text", "빠른 글자 그리기");
        t("Fast Items", "빠른 아이템 그리기");
        t("Game Priority (Windows)", "게임 우선순위 (Windows)");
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
        t("The player you are fighting. Hypixel's rules forbid it: there it shows only if you turn on Show On Hypixel.", "싸우고 있는 상대의 정보. 하이픽셀 규정상 금지라서, 하이픽셀에서는 Show On Hypixel을 켰을 때만 보입니다.");
        t("Show On Hypixel", "하이픽셀에서도 표시");
        t("Warns you when Mining Fatigue hits you (a Bed Wars trap).", "채굴 피로가 걸리는 순간 알려 줍니다(배드워즈 트랩).");
        t("Health of the player your arrow just hit (from the server's chat line).", "방금 화살로 맞힌 상대의 남은 체력(서버가 채팅으로 알려 주는 값).");
        t("The drop key will not throw away the sword or bow you are holding.", "버리기 키로 손에 든 검이나 활이 버려지지 않게 합니다.");
        t("Marks chests you have already opened (SkyWars, UHC).", "이미 열어 본 상자를 표시합니다(스카이워즈, UHC).");
        t("Important dropped items (golden apples, heads, gold) are drawn larger.", "중요한 드롭 아이템(황금 사과, 머리, 금)을 크게 그립니다.");
        t("Floating labels for the map middle (0, 0) and places you add with /nwp.", "맵 중앙(0, 0)과 /nwp로 추가한 장소를 떠 있는 표지로 보여 줍니다.");
        t("MINING FATIGUE", "채굴 피로");
        t("Middle", "중앙");
        t("Middle (0, 0)", "중앙 (0, 0)");
        t("Monthly needs an Urchin API key (Settings or the title screen).", "월간 스탯은 Urchin API 키가 필요합니다(설정 탭 또는 메인 화면).");
        t("Urchin has no record of this player from a month ago.", "Urchin에 이 플레이어의 한 달 전 기록이 없습니다.");
        t("Key: New Waypoint", "키: 웨이포인트 만들기");
        t("Key: Waypoint List", "키: 웨이포인트 목록");
        t("New Waypoint", "새 웨이포인트");
        t("Edit Waypoint", "웨이포인트 수정");
        t("Waypoints", "웨이포인트");
        t("Name", "이름");
        t("Color", "색");
        t("Cancel", "취소");
        t("Create", "만들기");
        t("Save", "저장");
        t("New", "새로 만들기");
        t("Show", "표시");
        t("Hide", "숨기기");
        t("Edit", "수정");
        t("No waypoints on this server yet.", "이 서버에는 아직 웨이포인트가 없습니다.");
        t("Give it a name.", "이름을 입력하세요.");
        t("Whole numbers only.", "정수만 입력할 수 있습니다.");
        t("Floating labels for the map middle (0, 0) and your own places. M adds one, N lists them (keys are set in Settings).", "맵 중앙(0, 0)과 직접 만든 장소를 떠 있는 표지로 보여 줍니다. M으로 만들고 N으로 목록을 엽니다(키는 Settings에서 정합니다).");
        t("This player has never joined Hypixel.", "하이픽셀에 접속한 적이 없는 플레이어입니다.");
        t("There is no player with that name.", "그런 이름의 플레이어가 없습니다.");
        t("No stats source: set a Hypixel API key in Settings or on the title screen.", "스탯을 가져올 곳이 없습니다: 설정 탭이나 메인 화면에서 Hypixel API 키를 넣으세요.");
        t("API KEYS", "API 키");
        t("HYPIXEL API KEY", "HYPIXEL API 키");
        t("URCHIN API KEY", "URCHIN API 키");
        t("SERAPH API KEY", "SERAPH API 키");
        t("GET KEY", "키 받기");
        t("DONE", "완료");
        t("Click, then type or paste (Ctrl+V)", "클릭한 뒤 입력하거나 붙여넣기 (Ctrl+V)");
        t("Saved on this PC only. Never shared with a profile.", "이 PC에만 저장됩니다. 프로필과 함께 공유되지 않습니다.");
        t("Stats Overlay and /ns need the Hypixel key.", "Stats Overlay와 /ns 에는 Hypixel 키가 필요합니다.");
        t("Seraph API Key", "Seraph API 키");
        t("Sound", "소리");
        t("Show Text", "글자 표시");
        t("Stay For (seconds)", "표시 시간(초)");
        t("Text Color", "글자 색");
        t("Hide The Chat Line", "채팅 줄 숨기기");
        t("Swords", "검");
        t("Bows", "활");
        t("Pickaxes And Axes", "곡괭이와 도끼");
        t("Mark Color", "표시 색");
        t("Fill Opacity %", "채우기 불투명도 %");
        t("Outline", "테두리");
        t("Size", "크기");
        t("Golden Apples", "황금 사과");
        t("Apples", "사과");
        t("Gold Ingots", "금괴");
        t("Heads", "머리");
        t("Diamonds And Emeralds", "다이아몬드와 에메랄드");
        t("Ender Pearls", "엔더 진주");
        t("Show Distance", "거리 표시");
        t("Hide Within (blocks)", "이 거리 안에서는 숨김(블록)");
        t("Bed Wars: the upgrades and traps your team has bought.", "배드워즈: 우리 팀이 산 업그레이드와 함정.");
        t("Client-side time of day.", "내 화면에서만 시간대(낮·밤)를 바꿉니다.");
        t("Resize or hide big on-screen titles.", "화면 중앙에 뜨는 큰 글자의 크기를 바꾸거나 숨깁니다.");
        t("Tap sneak to stay sneaking.", "웅크리기 키를 한 번 누르면 계속 웅크립니다.");
        t("Always sprint.", "항상 달립니다.");
        t("Keeps you sprinting without holding the key.", "키를 누르고 있지 않아도 계속 달립니다.");
        t("More vivid colours. Needs OptiFine Fast Render off.", "색을 더 선명하게 만듭니다. OptiFine의 Fast Render를 꺼야 합니다.");
        t("More vivid colours.", "색을 더 선명하게 만듭니다.");
        t("Hold the zoom key to zoom (set the key in Settings).", "줌 키를 누르고 있는 동안 확대합니다(키는 Settings에서 정합니다).");

        t("Your own character on screen, as others see you: skin, items, name and health.", "내 캐릭터를 화면에 띄웁니다. 남이 보는 모습 그대로 스킨, 아이템, 이름, 체력이 보입니다.");
        t("Ping numbers, a blurred background and a cleaner tab list.", "탭 목록에 핑 숫자를 넣고, 배경을 흐리게 하고, 깔끔하게 정리합니다.");
        // ---- the other sentences: hints, notices and messages ----
        t("Copied chat message", "채팅 메시지를 복사했습니다");
        t("Noctua recovered from a crash", "Noctua가 충돌에서 복구했습니다");
        t("The game hit an error but did not have to close. You were disconnected to keep things stable.", "게임에 오류가 났지만 꺼지지는 않았습니다. 안정성을 위해 서버 연결을 끊었습니다.");
        t("Drag to move   |   Scroll to resize   |   Right-click to reset size   |   ESC to save", "드래그: 이동   |   스크롤: 크기 조절   |   우클릭: 크기 초기화   |   ESC: 저장");
        t("  -  click to update", "  -  클릭해서 업데이트");
        t("Not affiliated with Mojang or Microsoft", "Mojang 및 Microsoft와 관련이 없습니다");
        t("No servers yet. Press + ADD.", "서버가 없습니다. + ADD를 누르세요.");
        t("No mods found", "찾는 모드가 없습니다");
        t("Each profile stores every mod's on/off state, settings and HUD layout.", "프로필에는 모든 모드의 켬/끔 상태, 설정, HUD 배치가 저장됩니다.");
        t("Every mod's on/off state, settings and HUD layout. Share makes a file a friend can import (without API keys).", "모든 모드의 켬/끔 상태, 설정, HUD 배치가 저장됩니다. Share는 친구가 가져올 수 있는 파일을 만듭니다(API 키 제외).");
        t("New profile name...", "새 프로필 이름...");
        t("No profiles yet. Type a name above and press Save.", "프로필이 없습니다. 위에 이름을 입력하고 Save를 누르세요.");
        t("Put the file in noctua-profiles/import and press Import File again.", "파일을 noctua-profiles/import 폴더에 넣고 Import File을 다시 누르세요.");
        t("Saved.", "저장했습니다.");
        t("Enter a name first.", "먼저 이름을 입력하세요.");
        t("Could not write the file.", "파일을 쓰지 못했습니다.");
        t("File not found.", "파일을 찾을 수 없습니다.");
        t("That file is too big to be a profile.", "프로필이라기엔 파일이 너무 큽니다.");
        t("That file is not a Noctua profile.", "Noctua 프로필 파일이 아닙니다.");
        t("Select a mod", "모드를 선택하면");
        t("to see its settings here.", "여기에 설정이 표시됩니다.");
        t("Press a key...", "키를 누르세요...");
        t("Click to type...", "클릭해서 입력...");
        t("Sign in with a Minecraft account to use the store.", "상점을 쓰려면 마인크래프트 계정으로 로그인하세요.");
        t("Could not reach the Noctua servers.", "Noctua 서버에 연결하지 못했습니다.");
        t("Kill message saved!", "킬 메시지를 저장했습니다!");
        t("Daily Rubies claimed!", "오늘의 루비를 받았습니다!");
        t("Not enough Rubies.", "루비가 부족합니다.");
        t("You already own this.", "이미 가지고 있습니다.");
        t("You do not own this.", "가지고 있지 않은 아이템입니다.");
        t("Daily Rubies are not available right now.", "지금은 오늘의 루비를 받을 수 없습니다.");
        t("This needs Noctua+.", "Noctua+가 필요합니다.");
        t("Mojang could not confirm your account. Restart the game and try again.", "Mojang이 계정을 확인하지 못했습니다. 게임을 다시 켜고 시도해 주세요.");
        t("Too many attempts. Try again in a few minutes.", "시도가 너무 많습니다. 몇 분 뒤에 다시 해 주세요.");
        t("That item is no longer sold.", "더 이상 판매하지 않는 아이템입니다.");
        t("No resource pack", "리소스 팩 없음");
        t("Screenshot saved", "스크린샷 저장됨");
        t("Copy the image to the clipboard", "이미지를 클립보드에 복사");
        t("Delete this screenshot", "이 스크린샷 삭제");
        t("Open the screenshots folder", "스크린샷 폴더 열기");
        t("Copy the file path", "파일 경로 복사");
        t("Screenshot copied to the clipboard.", "스크린샷을 클립보드에 복사했습니다.");
        t("That screenshot no longer exists.", "그 스크린샷은 이미 없습니다.");
        t("Your kill messages", "내 킬 메시지");
        t("Buy it to write the lines shown for your kills, final kills and beds.", "구매하면 킬, 파이널 킬, 침대 파괴 때 나오는 문구를 직접 쓸 수 있습니다.");
        t("The store is not available", "상점을 이용할 수 없습니다");
        t("Connecting to the Noctua servers...", "Noctua 서버에 연결하는 중...");
        t("Purchased!", "구매 완료!");
        t("You do not own any of these yet.", "아직 가진 것이 없습니다.");
        t("Nothing here yet.", "아직 아무것도 없습니다.");
        t("Join a world to see it on you", "월드에 들어가면 착용한 모습을 볼 수 있습니다");
        t("Click the card to select it", "카드를 클릭해서 고르세요");
        t("It is yours now.", "이제 내 것입니다.");
        t("Not a member", "가입하지 않음");
        t("Noctua+ is given out by the admin.", "Noctua+는 관리자가 지급합니다.");
        t("Contact the admin to join.", "가입하려면 관리자에게 문의하세요.");
        t("Shown on your name tag, in chat and in the tab list for players using Noctua.", "Noctua를 쓰는 유저에게 이름표, 채팅, 탭 목록에서 보입니다.");
        t("To buy Rubies, contact the admin.", "루비를 사려면 관리자에게 문의하세요.");
        t("The admin adds the Rubies to your account by hand.", "관리자가 계정에 루비를 직접 넣어 줍니다.");
        t("Quick Play only works on Hypixel.", "Quick Play는 하이픽셀에서만 됩니다.");
        t("Looked-up players cleared.", "검색한 유저를 모두 지웠습니다.");
        t("Hide Cheater Tag For", "치터 태그를 숨길 유저");
        t("Hypixel Nick", "하이픽셀 닉");
        r("No nick set", "^No nick set\\. (.*)$", "설정된 닉이 없습니다. $1");
        r("Your nick", "^Your nick: (.*)$", "내 닉: $1");
        r("Cheater tags are shown", "^Cheater tags are shown for everyone\\. (.*)$", "모든 유저의 치터 태그를 표시합니다. $1");
        r("Cheater tags hidden", "^Cheater tags hidden on this PC for: (.*)$", "이 PC에서 치터 태그를 숨긴 유저: $1");
        t("Held item drawn smaller and swung slower (looks only).", "든 아이템을 작게 그리고 천천히 휘두릅니다(보이는 것만 바뀝니다).");
        t("Swing Speed", "휘두르는 속도");
        t("Swords Only", "검일 때만");
        t("Offset X", "가로 위치");
        t("Offset Y", "세로 위치");
        t("Bed Wars: how long the game took, with a record for every mode.", "배드워즈: 게임이 얼마나 걸렸는지 재고, 모드별 기록을 기억합니다.");
        t("Chat At End", "끝날 때 채팅으로");
        t("Display", "화면에 표시");
        t("Both", "둘 다");
        t("Record On Display", "화면에 기록 표시");
        t("Game Timer records cleared.", "게임 타이머 기록을 지웠습니다.");
        t("No finished game yet. Records appear after a Bed Wars game ends.", "아직 끝난 게임이 없습니다. 배드워즈 게임이 끝나면 기록이 생깁니다.");
        t("That is not a player name.", "플레이어 이름이 아닙니다.");
        t("Turn Stats Overlay on first (Right Shift > Hypixel).", "먼저 Stats Overlay를 켜세요 (Right Shift > Hypixel).");
        t("Removed.", "지웠습니다.");

        // sentences with a name or a number in them: {a word they always contain, their shape, the Korean}
        r("Report saved", "^Report saved to crash-reports/(.*)$", "보고서 저장 위치: crash-reports/$1");
        r("click to update", "^Update (\\S+) available  -  click to update$", "업데이트 $1 사용 가능  -  클릭해서 받기");
        r("available", "^Update (\\S+) available$", "업데이트 $1 사용 가능");
        r("Downloading", "^Downloading (\\S+)  (\\d+)%$", "$1 내려받는 중  $2%");
        r("restart to apply", "^(\\S+) is ready - restart to apply$", "$1 준비 완료 - 재시작하면 적용됩니다");
        r("Update ", "^Update (\\S+): (.*)$", "업데이트 $1 실패: $2");
        r("Press Load", "^Imported \\\"(.*)\\\"\\. Press Load to use it\\.$", "\"$1\" 프로필을 가져왔습니다. Load를 눌러 적용하세요.");
        r("Press Load", "^Imported (\\d+) files? \\(\\\"(.*)\\\"\\)\\. Press Load to use it\\.$", "파일 $1개를 가져왔습니다(\"$2\"). Load를 눌러 적용하세요.");
        r("Loaded ", "^Loaded (.*)\\.$", "$1 프로필을 불러왔습니다.");
        r("Updated ", "^Updated (.*)\\.$", "$1 프로필을 덮어썼습니다.");
        r("Deleted ", "^Deleted (.*)\\.$", "$1 삭제했습니다.");
        r("send that file", "^Saved noctua-profiles/(.*) - send that file to a friend\\.$", "noctua-profiles/$1 저장 완료 - 이 파일을 친구에게 보내세요.");
        r("same as above", "^same as above - e\\.g\\. (.*)$", "위와 같음 - 예: $1");
        r("left as the server", "^left as the server writes it - e\\.g\\. (.*)$", "서버 문구 그대로 - 예: $1");
        r("Rubies every day", "^Coloured name for every Noctua user  -  (.*) Rubies every day$", "모든 Noctua 유저에게 보이는 색 닉네임  -  매일 루비 $1개");
        r("Active until", "^Active until (.*)$", "$1까지 이용 중");
        r("servers answered", "^The Noctua servers answered: (.*)$", "Noctua 서버 응답: $1");
        r("Could not copy", "^Could not copy the screenshot: (.*)$", "스크린샷을 복사하지 못했습니다: $1");
        r("Could not delete", "^Could not delete (.*)\\.$", "$1 파일을 지우지 못했습니다.");
        r("Build limit", "^Build limit(?: on (§f.*?§7))? is Y (§f\\S+?)§7\\. The top layer is darkened from now on\\.$", "건축 제한 높이 $1 Y $2§7. 이제 맨 위층이 어둡게 표시됩니다.");
        r("Monthly FKDR is unavailable", "^Monthly FKDR is unavailable: (.*)$", "Monthly FKDR을 가져올 수 없습니다: $1");
        r("Threat: ", "^Threat: (.*)$", "위험: $1");
        r("on the overlay", "^Showing (.*) on the overlay and the tab list\\. (.*) removes them\\.$", "$1 오버레이와 탭 목록에 표시합니다. $2 로 지울 수 있습니다.");
        r(" is empty.", "^Your (blacklist|safelist) is empty\\.$", "$1가 비어 있습니다.");
        r("Removed ", "^Removed (.*)\\.$", "$1 지웠습니다.");
        r(" is not on a list.", "^(.*) is not on a list\\.$", "$1 유저는 목록에 없습니다.");
        r(" to your ", "^Added (.*) to your (blacklist|safelist)(.*)$", "$1 유저를 $2에 추가했습니다$3");

        // ---- the menu's own labels: tabs, headings, buttons and the client settings (mods and their settings keep their English names) ----
        t("ALL", "전체");
        t("All", "전체");
        t("HYPIXEL", "하이픽셀");
        t("Hypixel", "하이픽셀");
        t("VISUAL", "시각적");
        t("Visual", "시각적");
        t("COSMETICS", "치장품");
        t("Cosmetics", "치장품");
        t("PERFORMANCE", "성능");
        t("Performance", "성능");
        t("STORE", "상점");
        t("Store", "상점");
        t("OPTIONS", "설정");
        t("ALL MODS", "전체 모드");
        t("All mods", "전체 모드");
        t("SEARCH", "검색");
        t("Search", "검색");
        t("Search mods...", "모드 검색...");
        t("EDIT HUD", "HUD 편집");
        t("Settings", "설정");
        t("Profiles", "프로필");
        t("Save Current Settings", "현재 설정 저장");
        t("Load", "불러오기");
        t("Overwrite", "덮어쓰기");
        t("Delete", "삭제");
        t("Share", "공유");
        t("Import File", "파일 가져오기");
        t("Choosing...", "고르는 중...");
        t("ACTIVE", "사용 중");
        t("Position & size", "위치와 크기");
        t("HUD Editor", "HUD 편집기");
        t("Not set", "지정 안 됨");
        t("NONE", "없음");
        t("MODS", "모드");
        t("Theme", "테마");
        t("Dark", "어둡게");
        t("Glass", "유리");
        t("Corners", "모서리");
        t("Rounded", "둥글게");
        t("Square", "각지게");
        t("Menu Blur", "메뉴 흐림");
        t("Blur Strength", "흐림 강도");
        t("Menu Size (%)", "메뉴 크기");
        t("Font", "글꼴");
        t("Smooth", "부드럽게");
        t("Noctua Icon Next To Names", "이름 옆에 Noctua 아이콘");
        t("Auto Update", "자동 업데이트");
        t("Language", "언어");
        t("Key: Open This Menu", "키: 이 메뉴 열기");
        t("Key: Zoom (hold)", "키: 줌 (누르는 동안)");
        t("Key: Quick Play", "키: Quick Play");
        t("Key: Korean / English", "키: 한/영 전환");
        t("SINGLEPLAYER", "싱글플레이");
        t("MULTIPLAYER", "멀티플레이");
        t("QUIT", "종료");
        t("FORGE MODS", "Forge 모드");
        t("+ ADD", "+ 추가");
        t("ADD A SERVER", "서버 추가");
        t("EDIT SERVER", "서버 수정");
        t("NAME", "이름");
        t("ADDRESS", "주소");
        t("SAVE", "저장");
        t("CANCEL", "취소");
        t("EDIT", "수정");
        t("DELETE", "삭제");
        t("CLOSE", "닫기");
        t("Capes", "망토");
        t("Wings", "날개");
        t("Hats", "모자");
        t("Shields", "방패");
        t("Extras", "기타");
        t("Owned only", "보유한 것만");
        t("Owned", "보유");
        t("Wearing", "착용 중");
        t("WEARING", "착용 중");
        t("BUY", "구매");
        t("BUYING...", "구매 중...");
        t("CONFIRM PURCHASE", "구매 확인");
        t("EQUIP", "착용");
        t("EQUIP NOW", "바로 착용");
        t("TAKE OFF", "해제");
        t("TRY AGAIN", "다시 시도");
        t("PURCHASED", "구매 완료");
        t("Price", "가격");
        t("After purchase", "구매 후");
        t("Rubies left", "남은 루비");
        t("Your Rubies", "내 루비");
        t("Daily Rubies", "오늘의 루비");
        t("COME BACK TOMORROW", "내일 다시 오세요");
        t("Free", "무료");
        t("GET", "받기");
        t("ANIMATED", "움직임");
        t("PRESETS", "프리셋");
        t("NUMBER COLOR", "숫자 색");
        t("KILL", "킬");
        t("FINAL", "파이널");
        t("BED", "침대");
        t("Kill message", "킬 메시지");
        t("Name colour", "이름 색");
        r(" ENABLED", "^(\\d+) OF (\\d+) ENABLED$", "$2개 중 $1개 켜짐");
        r("BUY FOR ", "^BUY FOR (.*)$", "$1에 구매");
        r("CLAIM ", "^CLAIM (.*)$", "$1 받기");
        r(" MORE", "^NEED (.*) MORE$", "$1 더 필요");
        r("  -  owned", "^(.*)  -  owned$", "$1  -  보유");
        r("  -  wearing", "^(.*)  -  wearing$", "$1  -  착용 중");
    }
}
