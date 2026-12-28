/*
 * vlabeler-launcher.c (v1.1)
 * High-Responsiveness Native Windows Launcher for vLabeler
 * Dynamically resolves vLabeler.exe or versioned vlabeler-jvm-*.jar without
 * hardcoded version strings, using bounds-checked wide-character formatting.
 *
 * Made And Checked By DELTA SYNTH & Gemini AI
 * Original by vLabeler Thai Community & System Architect
 */

#ifdef _WIN32
#include <windows.h>
#include <wchar.h>
#include <stdio.h>
#else
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#endif

#define APP_NAME L"vLabeler"
#define DEFAULT_JVM_ARGS L"-Xms512M -Xmx2G -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:+UseStringDeduplication -Dfile.encoding=UTF-8"

#ifdef _WIN32

static int find_vlabeler_jar(const wchar_t *app_dir, wchar_t *out_jar_path, size_t out_count) {
    wchar_t search_pattern[MAX_PATH];
    _snwprintf(search_pattern, MAX_PATH, L"%s\\app\\vlabeler-jvm-*.jar", app_dir);
    search_pattern[MAX_PATH - 1] = L'\0';

    WIN32_FIND_DATAW find_data;
    HANDLE hFind = FindFirstFileW(search_pattern, &find_data);
    if (hFind == INVALID_HANDLE_VALUE) {
        return 0;
    }

    _snwprintf(out_jar_path, out_count, L"%s\\app\\%s", app_dir, find_data.cFileName);
    out_jar_path[out_count - 1] = L'\0';
    FindClose(hFind);
    return 1;
}

static int launch_native_exe(const wchar_t *exe_path, const wchar_t *work_dir, const wchar_t *args) {
    wchar_t cmd_line[32768];
    if (args && wcslen(args) > 0) {
        _snwprintf(cmd_line, 32768, L"\"%s\" %s", exe_path, args);
    } else {
        _snwprintf(cmd_line, 32768, L"\"%s\"", exe_path);
    }
    cmd_line[32767] = L'\0';

    STARTUPINFOW si;
    PROCESS_INFORMATION pi;
    ZeroMemory(&si, sizeof(si));
    si.cb = sizeof(si);
    ZeroMemory(&pi, sizeof(pi));

    DWORD flags = CREATE_DEFAULT_ERROR_MODE | ABOVE_NORMAL_PRIORITY_CLASS;
    if (!CreateProcessW(NULL, cmd_line, NULL, NULL, FALSE, flags, NULL, work_dir, &si, &pi)) {
        return 1;
    }

    CloseHandle(pi.hProcess);
    CloseHandle(pi.hThread);
    return 0;
}

static int launch_main_gui(const wchar_t *app_dir, const wchar_t *args) {
    wchar_t native_exe[MAX_PATH];
    _snwprintf(native_exe, MAX_PATH, L"%s\\Publish\\vLabeler.exe", app_dir);
    native_exe[MAX_PATH - 1] = L'\0';
    if (GetFileAttributesW(native_exe) != INVALID_FILE_ATTRIBUTES) {
        wchar_t publish_dir[MAX_PATH];
        _snwprintf(publish_dir, MAX_PATH, L"%s\\Publish", app_dir);
        publish_dir[MAX_PATH - 1] = L'\0';
        return launch_native_exe(native_exe, publish_dir, args);
    }

    wchar_t jar_path[MAX_PATH];
    if (!find_vlabeler_jar(app_dir, jar_path, MAX_PATH)) {
        MessageBoxW(
            NULL,
            L"vLabeler executable or JAR was not found.\nPlease run Build_Publish.bat first.",
            APP_NAME,
            MB_OK | MB_ICONERROR
        );
        return 1;
    }

    wchar_t javaw_path[MAX_PATH];
    _snwprintf(javaw_path, MAX_PATH, L"%s\\runtime\\bin\\javaw.exe", app_dir);
    javaw_path[MAX_PATH - 1] = L'\0';

    int use_bundled = (GetFileAttributesW(javaw_path) != INVALID_FILE_ATTRIBUTES);

    wchar_t cmd_line[32768];
    if (use_bundled) {
        _snwprintf(
            cmd_line, 32768, L"\"%s\" %s -jar \"%s\"%s%s",
            javaw_path, DEFAULT_JVM_ARGS, jar_path,
            (args && wcslen(args) > 0) ? L" " : L"",
            (args && wcslen(args) > 0) ? args : L""
        );
    } else {
        _snwprintf(
            cmd_line, 32768, L"javaw %s -jar \"%s\"%s%s",
            DEFAULT_JVM_ARGS, jar_path,
            (args && wcslen(args) > 0) ? L" " : L"",
            (args && wcslen(args) > 0) ? args : L""
        );
    }
    cmd_line[32767] = L'\0';

    STARTUPINFOW si;
    PROCESS_INFORMATION pi;
    ZeroMemory(&si, sizeof(si));
    si.cb = sizeof(si);
    ZeroMemory(&pi, sizeof(pi));

    DWORD flags = CREATE_DEFAULT_ERROR_MODE | ABOVE_NORMAL_PRIORITY_CLASS;
    if (!CreateProcessW(NULL, cmd_line, NULL, NULL, FALSE, flags, NULL, app_dir, &si, &pi)) {
        ShellExecuteW(NULL, L"open", jar_path, args, app_dir, SW_SHOWNORMAL);
        return 1;
    }

    CloseHandle(pi.hProcess);
    CloseHandle(pi.hThread);
    return 0;
}

int WINAPI wWinMain(HINSTANCE hInstance, HINSTANCE hPrevInstance, PWSTR pCmdLine, int nCmdShow) {
    (void)hInstance;
    (void)hPrevInstance;
    (void)nCmdShow;

    wchar_t module_path[MAX_PATH];
    DWORD len = GetModuleFileNameW(NULL, module_path, MAX_PATH);
    if (len == 0 || len >= MAX_PATH) {
        return 1;
    }

    wchar_t *last_slash = wcsrchr(module_path, L'\\');
    if (last_slash) {
        *last_slash = L'\0';
    }

    return launch_main_gui(module_path, pCmdLine);
}

int main(int argc, char *argv[]) {
    (void)argc;
    (void)argv;
    return wWinMain(GetModuleHandleW(NULL), NULL, GetCommandLineW(), SW_SHOWNORMAL);
}

#else

int main(int argc, char *argv[]) {
    (void)argc;
    (void)argv;
    printf("vLabeler High-Speed Launcher (POSIX Stub)\n");
    return 0;
}

#endif
