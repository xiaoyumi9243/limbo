/*
 * Android compatibility helpers for QEMU.
 *
 * bionic only declares/implements openpty() from API 23 and shm_open()/
 * shm_unlink() from API 26, while Limbo is built against API 21. These tiny
 * wrappers keep the symbols resolvable on every device; QEMU itself only
 * reaches them for -serial pty and memory-backend-shm, which Limbo does not use.
 */
#include <errno.h>
#include <fcntl.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <termios.h>
#include <unistd.h>

int openpty(int *amaster, int *aslave, char *name,
            const struct termios *termp, const struct winsize *winp)
{
    int master, slave;
    char *slavename;

    master = posix_openpt(O_RDWR | O_NOCTTY);
    if (master < 0) {
        return -1;
    }
    if (grantpt(master) != 0 || unlockpt(master) != 0) {
        close(master);
        return -1;
    }
    slavename = ptsname(master);
    if (slavename == NULL) {
        close(master);
        return -1;
    }
    slave = open(slavename, O_RDWR | O_NOCTTY);
    if (slave < 0) {
        close(master);
        return -1;
    }
    if (termp != NULL) {
        tcsetattr(slave, TCSAFLUSH, termp);
    }
    if (winp != NULL) {
        ioctl(slave, TIOCSWINSZ, winp);
    }
    if (name != NULL) {
        strcpy(name, slavename);
    }
    *amaster = master;
    *aslave = slave;
    return 0;
}

int shm_open(const char *name, int oflag, mode_t mode)
{
    (void)name;
    (void)oflag;
    (void)mode;
    errno = ENOSYS;
    return -1;
}

int shm_unlink(const char *name)
{
    (void)name;
    errno = ENOSYS;
    return -1;
}
