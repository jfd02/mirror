#pragma once

#include <cstdio>
#include <cstdlib>

#define ALOGD(...) ((void)0)
#define ALOGE(...) do { std::fprintf(stderr, __VA_ARGS__); std::fputc('\n', stderr); } while (false)
#define ALOGW(...) ALOGE(__VA_ARGS__)
#define LOG_ALWAYS_FATAL_IF(condition, ...) do { if (condition) std::abort(); } while (false)

// Android logs malformed font metadata to a system event buffer.
inline int android_errorWriteLog(int, const char*) { return 0; }
