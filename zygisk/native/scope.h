#pragma once
#include <string_view>
namespace xa {
inline const char* scope_marker(std::string_view name) {
    if (name == "com.tencent.mobileqq" || name == "com.tencent.mobileqq:tool") return "disable_qq";
    if (name == "com.tencent.tim" || name == "com.tencent.tim:tool") return "disable_tim";
    return nullptr;
}
}
