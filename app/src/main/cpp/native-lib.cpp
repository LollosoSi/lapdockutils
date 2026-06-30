#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <fcntl.h>
#include <unistd.h>
#include <linux/uinput.h>
#include <android/log.h>

#define LOG_TAG "LAPDOCK_C_STDIN"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

int uinput_fd = -1;

void send_event(int fd, uint16_t type, uint16_t code, int32_t value) {
    struct input_event ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = type;
    ev.code = code;
    ev.value = value;
    write(fd, &ev, sizeof(ev));
}

int init_uinput() {
    uinput_fd = open("/dev/uinput", O_WRONLY | O_NONBLOCK);
    if (uinput_fd < 0) return -1;

    ioctl(uinput_fd, UI_SET_EVBIT, EV_KEY);
    ioctl(uinput_fd, UI_SET_KEYBIT, BTN_LEFT);
    ioctl(uinput_fd, UI_SET_KEYBIT, BTN_RIGHT); // AGGIUNTO TASTO DESTRO

    ioctl(uinput_fd, UI_SET_EVBIT, EV_REL);
    ioctl(uinput_fd, UI_SET_RELBIT, REL_X);
    ioctl(uinput_fd, UI_SET_RELBIT, REL_Y);
    ioctl(uinput_fd, UI_SET_RELBIT, REL_WHEEL); // AGGIUNTA ROTELLINA SCROLL

    struct uinput_user_dev uidev;
    memset(&uidev, 0, sizeof(uidev));
    snprintf(uidev.name, UINPUT_MAX_NAME_SIZE, "Lapdock_Daemon_Mouse");
    uidev.id.bustype = BUS_USB;
    uidev.id.vendor  = 0x1234;
    uidev.id.product = 0x5678;
    uidev.id.version = 1;

    write(uinput_fd, &uidev, sizeof(uidev));
    if (ioctl(uinput_fd, UI_DEV_CREATE) < 0) return -1;
    return 0;
}

int main() {
    LOGI("=== AVVIO DEMONE C (PIPE STDIN) ===");
    if (init_uinput() < 0) return 1;
    setvbuf(stdin, NULL, _IONBF, 0);

    char buffer[64];
    while (fgets(buffer, sizeof(buffer), stdin) != NULL) {
        int dx = 0, dy = 0, click = -1, scroll = 0;

        // Ora leggiamo 4 variabili: dx, dy, click, scroll
        if (sscanf(buffer, "%d %d %d %d", &dx, &dy, &click, &scroll) >= 3) {

            if (dx != 0) send_event(uinput_fd, EV_REL, REL_X, dx);
            if (dy != 0) send_event(uinput_fd, EV_REL, REL_Y, dy);
            if (scroll != 0) send_event(uinput_fd, EV_REL, REL_WHEEL, scroll);

            // Gestione Click: 1/0 Left, 3/2 Right
            if (click == 1 || click == 0) {
                send_event(uinput_fd, EV_KEY, BTN_LEFT, click);
            } else if (click == 3) {
                send_event(uinput_fd, EV_KEY, BTN_RIGHT, 1); // Right Down
            } else if (click == 2) {
                send_event(uinput_fd, EV_KEY, BTN_RIGHT, 0); // Right Up
            }

            send_event(uinput_fd, EV_SYN, SYN_REPORT, 0);
        }
    }
    ioctl(uinput_fd, UI_DEV_DESTROY);
    close(uinput_fd);
    return 0;
}