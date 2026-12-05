#include "../native/scope.h"
#include <cassert>
#include <string_view>
int main(){
    using xa::scope_marker;using std::string_view;
    assert(string_view(scope_marker("com.tencent.mobileqq"))=="disable_qq");
    assert(string_view(scope_marker("com.tencent.mobileqq:tool"))=="disable_qq");
    assert(string_view(scope_marker("com.tencent.tim"))=="disable_tim");
    assert(string_view(scope_marker("com.tencent.tim:tool"))=="disable_tim");
    for(auto n:{"", "system_server", "com.tencent.mobileqq:MSF", "com.tencent.mobileqqi", "com.tencent.mobileqq.fake", "com.tencent.tim:tool_extra", "com.android.systemui"})assert(!scope_marker(n));
}
