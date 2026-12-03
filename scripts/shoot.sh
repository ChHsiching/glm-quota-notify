#!/usr/bin/env bash
# Shoots the app's screens on this project's own headless emulator (gqn_shot,
# port 5580). The owner's emulator (emulator-5554) is another session's: this
# script never addresses it, and every adb call names -s emulator-5580.
#
# usage: bash scripts/shoot.sh <path-to-debug.apk> <outdir> name=scenario[,theme=light|dark][,ts=1|2][,open=account][,acc=empty|new|invalid][,fail=allowances:key][,height=DP] ...
#   Statistics: open=stats,zrange=today|7d|30d,zstep=1,zm=credits|tokens,zby=model|type; fullh=<pixels> requests a taller capture.
#   example:
#     bash scripts/shoot.sh app/build/outputs/apk/debug/app-debug.apk \
#       /c/Users/Administrator/Git/gqn-impl/shots/t2/app \
#       head-light=normal,theme=light head-dark=normal,theme=dark head-ts2=normal,theme=light,ts=2
#
# An emulator session is heavy: the whole run holds the lock of this shared
# machine (heavy.sh), and the emulator is shut down at the end, always — also
# when a step fails. With GQN_LOCK_HELD=1 the script assumes the caller
# already holds the lock.
set -euo pipefail

IMPL=/c/Users/Administrator/Git/gqn-impl
SDK="${ANDROID_SDK_ROOT:-$LOCALAPPDATA/Android/Sdk}"
SDK="${SDK//\\//}"
EMULATOR="$SDK/emulator/emulator.exe"
ADB="$SDK/platform-tools/adb.exe"
SERIAL=emulator-5580
AVD=gqn_shot
BOOT_TIMEOUT=600

run_inner() {
    apk="$1"; shift
    outdir="$1"; shift
    mkdir -p "$outdir"

    if "$ADB" devices | grep -q '^emulator-5580[[:space:]]'; then
        echo "shoot: emulator-5580 already exists; refusing to touch it" >&2
        exit 1
    fi
    echo "shoot: starting $AVD headless on port 5580"
    # no -gpu flag: the AVD's config.ini decides (hw.gpu.enabled=no, like the owner's own AVDs);
    # forcing swiftshader here made the emulator reserve 4 GB and never finish booting here
    "$EMULATOR" -avd "$AVD" -port 5580 -no-window \
        -no-audio -no-boot-anim -no-snapshot > "$outdir/emulator.log" 2>&1 &
    emu_pid=$!

    cleanup() {
        echo "shoot: shutting the emulator down"
        if kill -0 "$emu_pid" 2>/dev/null; then
            "$ADB" -s "$SERIAL" shell wm size reset >/dev/null 2>&1 || true
            "$ADB" -s "$SERIAL" shell settings put system font_scale 1.0 >/dev/null 2>&1 || true
            if [ "${saved_heads_up:-null}" = "null" ]; then
                "$ADB" -s "$SERIAL" shell settings delete global heads_up_notifications_enabled >/dev/null 2>&1 || true
            else
                "$ADB" -s "$SERIAL" shell settings put global heads_up_notifications_enabled "$saved_heads_up" >/dev/null 2>&1 || true
            fi
            "$ADB" -s "$SERIAL" emu kill >/dev/null 2>&1 || true
        fi
        wait "$emu_pid" 2>/dev/null || true
    }
    trap cleanup EXIT

    # wait for the boot
    waited=0
    until "$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | grep -q 1; do
        sleep 2
        waited=$((waited + 2))
        if [ "$waited" -ge "$BOOT_TIMEOUT" ]; then
            echo "shoot: the emulator did not finish booting in ${BOOT_TIMEOUT}s" >&2
            exit 1
        fi
    done
    "$ADB" -s "$SERIAL" shell input keyevent KEYCODE_WAKEUP >/dev/null || true
    echo "shoot: boot complete after ${waited}s"

    # a static battery: the charging bolt would sit in the status bar of every shot
    "$ADB" -s "$SERIAL" shell dumpsys battery set ac 0 >/dev/null
    "$ADB" -s "$SERIAL" shell dumpsys battery set usb 0 >/dev/null
    "$ADB" -s "$SERIAL" shell dumpsys battery set level 86 >/dev/null
    "$ADB" -s "$SERIAL" shell dumpsys battery set status 4 >/dev/null

    echo "shoot: installing $(basename "$apk")"
    "$ADB" -s "$SERIAL" install -r "$apk" >/dev/null
    "$ADB" -s "$SERIAL" shell pm grant io.github.chhsiching.glmquotanotify.debug android.permission.POST_NOTIFICATIONS >/dev/null
    saved_heads_up=$("$ADB" -s "$SERIAL" shell settings get global heads_up_notifications_enabled | tr -d '\r')
    "$ADB" -s "$SERIAL" shell settings put global heads_up_notifications_enabled 1 >/dev/null

    for spec in "$@"; do
        name="${spec%%=*}"
        rest="${spec#*=}"
        scenario="normal"
        theme="light"
        ts="1"
        open=""
        acc=""
        accounts=""
        sec=""
        fail=""
        notif=""
        sec=""
        mode=""
        state=""
        setup=""
        zm=""
        zby=""
        ztab=""
        zwaste=""
        zrange=""
        zstep=""
        window_index=""
        cycle_index=""
        fullh=""
        height=""
        scroll=""
        curve=""
        IFS=',' read -r -a parts <<<"$rest"
        for part in "${parts[@]}"; do
            case "$part" in
                theme=light|theme=dark) theme="${part#theme=}" ;;
                ts=1|ts=2) ts="${part#ts=}" ;;
                open=*) open="${part#open=}" ;;
                acc=*) acc="${part#acc=}" ;;
                accounts=*) accounts="${part#accounts=}" ;;
                sec=*) sec="${part#sec=}" ;;
                fail=*) fail="${part#fail=}" ;;
                notif=*) notif="${part#notif=}" ;;
                sec=*) sec="${part#sec=}" ;;
                mode=*) mode="${part#mode=}" ;;
                state=*) state="${part#state=}" ;;
                setup=*) setup="${part#setup=}" ;;
                zm=*) zm="${part#zm=}" ;;
                zby=*) zby="${part#zby=}" ;;
                ztab=*) ztab="${part#ztab=}" ;;
                zwaste=*) zwaste="${part#zwaste=}" ;;
                zrange=*) zrange="${part#zrange=}" ;;
                zstep=*) zstep="${part#zstep=}" ;;
                w=*) window_index="${part#w=}" ;;
                c=*) cycle_index="${part#c=}" ;;
                fullh=*) fullh="${part#fullh=}" ;;
                height=*) height="${part#height=}" ;;
                scroll=tail) scroll="tail" ;;
                cur=week) curve="week" ;;
                *) scenario="$part" ;;
            esac
        done

        if [ -n "$notif" ] && [ "$notif" != "fgs" ] && [ "$notif" != "test" ]; then scenario="alert-$notif"; fi
        "$ADB" -s "$SERIAL" shell cmd statusbar collapse >/dev/null

        night="no"
        [ "$theme" = "dark" ] && night="yes"
        scale="1.0"
        [ "$ts" = "2" ] && scale="2.0"
        if [ -n "$height" ] && [ -n "$fullh" ]; then
            echo "choose height or fullh, not both" >&2
            exit 1
        elif [ -n "$height" ]; then
            [[ "$height" =~ ^[0-9]+$ ]] || { echo "invalid height: $height" >&2; exit 1; }
            "$ADB" -s "$SERIAL" shell wm size "1200x$((height * 3))" >/dev/null
        elif [ -n "$fullh" ]; then
            [[ "$fullh" =~ ^[0-9]+$ ]] || { echo "invalid fullh: $fullh" >&2; exit 1; }
            "$ADB" -s "$SERIAL" shell wm size "1200x$fullh" >/dev/null
        else
            "$ADB" -s "$SERIAL" shell wm size reset >/dev/null
        fi
        "$ADB" -s "$SERIAL" shell cmd uimode night "$night" >/dev/null
        "$ADB" -s "$SERIAL" shell settings put system font_scale "$scale" >/dev/null

        # start the runner on the scenario; -S forces a fresh instance, so the
        # extras are always read (a plain start delivers to the top instance,
        # whose recreation is not guaranteed); it follows the system theme and
        # the font scale, and the activity is recreated by the changes above
        extra=(-e scenario "$scenario")
        if [ -n "$open" ]; then extra+=(-e open "$open"); fi
        if [ -n "$acc" ]; then extra+=(-e acc "$acc"); fi
        if [ -n "$accounts" ]; then extra+=(-e accounts "$accounts"); fi
        if [ -n "$sec" ]; then extra+=(-e sec "$sec"); fi
        if [ -n "$fail" ]; then extra+=(-e fail "$fail"); fi
        if [ -n "$notif" ]; then extra+=(-e notif "$notif"); fi
        if [ -n "$sec" ]; then extra+=(-e sec "$sec"); fi
        if [ -n "$mode" ]; then extra+=(-e mode "$mode"); fi
        if [ -n "$state" ]; then extra+=(-e state "$state"); fi
        if [ -n "$setup" ]; then extra+=(-e setup "$setup"); fi
        if [ -n "$zm" ]; then extra+=(-e zm "$zm"); fi
        if [ -n "$zby" ]; then extra+=(-e zby "$zby"); fi
        if [ -n "$ztab" ]; then extra+=(-e ztab "$ztab"); fi
        if [ -n "$zwaste" ]; then extra+=(-e zwaste "$zwaste"); fi
        if [ -n "$zrange" ]; then extra+=(-e zrange "$zrange"); fi
        if [ -n "$zstep" ]; then extra+=(-e zstep "$zstep"); fi
        if [ -n "$window_index" ]; then extra+=(-e w "$window_index"); fi
        if [ -n "$cycle_index" ]; then extra+=(-e c "$cycle_index"); fi
        if [ -n "$notif" ] || [ -n "$accounts" ]; then "$ADB" -s "$SERIAL" logcat -c; fi
        "$ADB" -s "$SERIAL" shell am start -S -n io.github.chhsiching.glmquotanotify.debug/io.github.chhsiching.glmquotanotify.SeamActivity \
            "${extra[@]}" >/dev/null

        # Notification examples use the real system surface, expanded by a swipe.
        if [ -n "$notif" ]; then
            if [ "${GQN_NOTIF_WAIT:-1}" = "1" ]; then
                ready=0
                for attempt in {1..30}; do
                    if "$ADB" -s "$SERIAL" logcat -d -s 'GqnPreview:I' '*:S' | grep -F "posted:$notif" >/dev/null &&
                       "$ADB" -s "$SERIAL" shell dumpsys notification --noredact | grep -F 'pkg=io.github.chhsiching.glmquotanotify.debug' >/dev/null; then
                        ready=1
                        break
                    fi
                    sleep 1
                done
                if [ "$ready" != "1" ]; then
                    echo "diagnostic: notification was not posted within 30 seconds" >&2
                    "$ADB" -s "$SERIAL" logcat -d -s 'GqnPreview:I' 'AndroidRuntime:E' '*:S' || true
                    "$ADB" -s "$SERIAL" shell dumpsys notification --noredact | grep -F 'io.github.chhsiching.glmquotanotify.debug' || true
                    "$ADB" -s "$SERIAL" exec-out screencap -p > "$outdir/$name-timeout.png"
                    exit 1
                fi
                if [[ "$notif" = low30 || "$notif" = resetsoon || "$notif" = peaksoon || "$notif" = peakend ]]; then sleep 1; fi
            else
                sleep 3
            fi
            if [[ "$notif" = low30 || "$notif" = resetsoon || "$notif" = peaksoon || "$notif" = peakend || "$notif" = autoreset || "$notif" = fgs || "$notif" = test ]] || [ "${GQN_NOTIF_SHADE_HEADS:-0}" = "1" ]; then
                "$ADB" -s "$SERIAL" shell cmd statusbar expand-notifications >/dev/null
                sleep 2
                ready=0
                for attempt in {1..15}; do
                    MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" shell uiautomator dump /sdcard/gqn-window.xml >/dev/null
                    MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" exec-out cat /sdcard/gqn-window.xml > "$outdir/$name-ui.xml"
                    row=$(python -I "$(cygpath -w scripts/notification_row.py)" "$(cygpath -w "$outdir/$name-ui.xml")" "$notif")
                    case "$row" in
                        READY) ready=1; break ;;
                        TAP\ *) read -r _ x y <<<"$row"; "$ADB" -s "$SERIAL" shell input tap "$x" "$y" >/dev/null ;;
                    esac
                    sleep 1
                done
                if [ "$ready" != "1" ]; then
                    echo "shoot: notification row or its expanded action was not visible: $notif" >&2
                    exit 1
                fi
            else
                if [ "${GQN_NOTIF_DIAG:-0}" = "1" ]; then
                    "$ADB" -s "$SERIAL" exec-out screencap -p > "$outdir/$name-before.png"
                fi
                "$ADB" -s "$SERIAL" shell input swipe 600 220 600 760 400 >/dev/null
                sleep 1
            fi
        else
            if [ -n "$accounts" ]; then
                ready=0
                for attempt in {1..40}; do
                    if "$ADB" -s "$SERIAL" logcat -d -s 'GqnPreview:I' '*:S' | grep -F "accounts-ready:$accounts:$open" >/dev/null; then
                        ready=1
                        break
                    fi
                    sleep 1
                done
                if [ "$ready" != "1" ]; then
                    echo "shoot: account preview did not become ready: $name" >&2
                    "$ADB" -s "$SERIAL" logcat -d -s 'GqnPreview:I' 'AndroidRuntime:E' '*:S' || true
                    exit 1
                fi
            fi
            # Let the screen settle; the previous shot's screenshot chip must be gone.
            sleep 4
            "$ADB" -s "$SERIAL" shell input keyevent KEYCODE_WAKEUP >/dev/null
            sleep 4
            if [ "$curve" = "week" ]; then
                MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" shell uiautomator dump /sdcard/gqn-window.xml
                coords=$(MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" shell cat /sdcard/gqn-window.xml | python -c 'import re,sys,xml.etree.ElementTree as E; r=E.fromstring(sys.stdin.buffer.read()); n=next(x for x in r.iter("node") if x.get("text") == "每周"); a=list(map(int,re.findall(r"\d+",n.get("bounds")))); print((a[0]+a[2])//2,(a[1]+a[3])//2)')
                "$ADB" -s "$SERIAL" shell input tap $coords >/dev/null
                sleep 2
            fi
        fi
        if [ "$scroll" = "tail" ]; then
            swipe_start=$((${height:-869} * 3 - 150))
            if [ "$swipe_start" -gt 7500 ]; then swipe_start=7500; fi
            for unused in 1 2 3 4 5 6; do
                "$ADB" -s "$SERIAL" shell input swipe 600 "$swipe_start" 600 300 300 >/dev/null
            done
            sleep 2
        fi

        out="$outdir/$name.png"
        "$ADB" -s "$SERIAL" exec-out screencap -p > "$out"
        echo "shoot: $name -> $out"
        if [ "${GQN_NOTIF_DIAG:-0}" = "1" ] && [ -n "$notif" ]; then
            echo "diagnostic: notification permission"
            "$ADB" -s "$SERIAL" shell dumpsys package io.github.chhsiching.glmquotanotify.debug | grep -A 1 'android.permission.POST_NOTIFICATIONS' || true
            echo "diagnostic: notification records"
            "$ADB" -s "$SERIAL" shell dumpsys notification --noredact | grep -F 'io.github.chhsiching.glmquotanotify.debug' || true
            echo "diagnostic: debug app channel settings"
            "$ADB" -s "$SERIAL" shell dumpsys notification --noredact | awk '
                /AppSettings: io[.]github[.]chhsiching[.]glmquotanotify[.]debug/ { show=1 }
                show && /AppSettings:/ && $0 !~ /io[.]github[.]chhsiching[.]glmquotanotify[.]debug/ { exit }
                show { print }
            ' || true
            echo "diagnostic: app notification interruption policy"
            "$ADB" -s "$SERIAL" shell dumpsys notification --noredact | awk '
                /NotificationRecord\(/ {
                    if (show && $0 !~ /pkg=io[.]github[.]chhsiching[.]glmquotanotify[.]debug/) exit
                    if ($0 ~ /pkg=io[.]github[.]chhsiching[.]glmquotanotify[.]debug/) show=1
                }
                show && /NotificationRecord|[Ii]ntercept|[Ss]uppressed|[Ss]ound|[Vv]ibrat|[Ii]mportance/ { print }
            ' || true
            echo "diagnostic: debug runner"
            "$ADB" -s "$SERIAL" logcat -d -s 'GqnPreview:I' '*:S' || true
            case "$notif" in
                low30) expected='5 小时额度剩余 28%' ;;
                low15) expected='5 小时额度剩余 9%' ;;
                *) echo "diagnostic: no visual assertion for $notif" >&2; exit 1 ;;
            esac
            MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" shell uiautomator dump /sdcard/gqn-window.xml >/dev/null
            MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" exec-out cat /sdcard/gqn-window.xml > "$outdir/$name-ui.xml"
            if ! grep -Fq "$expected" "$outdir/$name-ui.xml"; then
                echo "diagnostic: notification title is not visible on the initial surface: $expected" >&2
                if [ "$notif" != "low15" ]; then exit 1; fi
                "$ADB" -s "$SERIAL" shell cmd statusbar expand-notifications >/dev/null
                sleep 3
                "$ADB" -s "$SERIAL" shell input swipe 600 800 600 1300 350 >/dev/null
                sleep 1
                "$ADB" -s "$SERIAL" exec-out screencap -p > "$outdir/$name-shade.png"
                MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" shell uiautomator dump /sdcard/gqn-window.xml >/dev/null
                MSYS_NO_PATHCONV=1 "$ADB" -s "$SERIAL" exec-out cat /sdcard/gqn-window.xml > "$outdir/$name-shade-ui.xml"
                if ! grep -Fq "$expected" "$outdir/$name-shade-ui.xml" ||
                   ! grep -Fq '使用重置额度' "$outdir/$name-shade-ui.xml"; then
                    echo "diagnostic: expanded shade did not show the notification and its native action" >&2
                    exit 1
                fi
                echo "diagnostic: expanded shade fallback verified"
            else
                echo "diagnostic: visible notification title verified"
            fi
        fi
        if [ -n "$height" ] || [ -n "$fullh" ]; then "$ADB" -s "$SERIAL" shell wm size reset >/dev/null; fi
        if [ -n "$notif" ]; then sleep 1; else sleep 10; fi
    done
}

if [ "${GQN_LOCK_HELD:-0}" != "1" ]; then
    echo "shoot: holding the lock for the whole session"
    exec env GQN_LOCK_HELD=1 bash "$IMPL/tools/heavy.sh" "#2 shoot" -- "$0" "$@"
else
    run_inner "$@"
fi
