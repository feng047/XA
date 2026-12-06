// XA standalone loader. ART engine and JNI bridge adapted from GPL TCQT 4.0.2.
#include <sys/types.h>
#include <cstdint>
#include "zygisk.hpp"
#include "scope.h"
#include "jni_bridge.h"
#include "payload.h"
#include "log_file.h"
#include <android/log.h>
#include <sys/stat.h>
#include <sys/system_properties.h>
#include <fcntl.h>
#include <unistd.h>
#include <cerrno>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>

namespace {
constexpr const char* TAG = "XA-Zygisk";
constexpr size_t MAX_APK = 128u * 1024u * 1024u;
void log(const char* s) { tcqt::tcqt_log_write(ANDROID_LOG_INFO, "%s", s); __android_log_write(ANDROID_LOG_INFO, TAG, s); }
bool failed(JNIEnv* env) {
    if (!env->ExceptionCheck()) return false;
    env->ExceptionDescribe(); env->ExceptionClear(); return true;
}
std::string text(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* p = env->GetStringUTFChars(value, nullptr);
    if (!p) return {};
    std::string out(p); env->ReleaseStringUTFChars(value, p); return out;
}
bool read_payload(int fd, std::vector<uint8_t>& out) {
    struct stat st{};
    if (fstat(fd,&st) || !S_ISREG(st.st_mode) || st.st_size <= 0 || uint64_t(st.st_size)>MAX_APK) return false;
    out.resize(static_cast<size_t>(st.st_size));
    for (size_t pos=0;pos<out.size();) {
        ssize_t n=read(fd,out.data()+pos,out.size()-pos);
        if(n<0&&errno==EINTR)continue;
        if(n<=0)return false;
        pos+=static_cast<size_t>(n);
    }
    return true;
}
bool save_payload(const std::string& data, const std::vector<uint8_t>& bytes, std::string& dest) {
    // App-private directory; do not follow symlinks or chmod an existing path.
    const std::string dir=data+"/.xa-zygisk";
    if(mkdir(dir.c_str(),0700)&&errno!=EEXIST)return false;
    struct stat st{};
    if(lstat(dir.c_str(),&st)||!S_ISDIR(st.st_mode)||st.st_uid!=getuid()||(st.st_mode&0077))return false;
    // Content fingerprint for stable per-version cache path, not an authentication check.
    uint64_t hash=14695981039346656037ULL;
    for(auto b:bytes){hash^=b;hash*=1099511628211ULL;}
    char name[32];std::snprintf(name,sizeof(name),"%016llx",static_cast<unsigned long long>(hash));
    dest=dir+"/payload-"+name+".apk";
    std::string temp=dir+"/payload-XXXXXX";
    std::vector<char> path(temp.begin(),temp.end());path.push_back(0);
    int fd=mkstemp(path.data());if(fd<0)return false;
    // Android 14+ dynamically loaded APK must be read-only before writing.
    bool ok=fchmod(fd,0400)==0;
    for(size_t pos=0;ok&&pos<bytes.size();){
        ssize_t n=write(fd,bytes.data()+pos,bytes.size()-pos);
        if(n<0&&errno==EINTR)continue;
        if(n<=0){ok=false;break;}pos+=static_cast<size_t>(n);
    }
    if(ok)ok=fsync(fd)==0;
    if(close(fd)!=0)ok=false;
    if(ok)ok=rename(path.data(),dest.c_str())==0;
    if(!ok)unlink(path.data());
    return ok;
}
void bootstrap(JNIEnv* env,const std::string& process,const std::string& data,const std::string& apk,bool trace){
    // Read-only file loader retains APK resources / META-INF / lib entry access needed by XA.
    // Parent is system, not QQ, so bundled Kotlin/Compose classes cannot be shadowed.
    jclass cls=env->FindClass("java/lang/ClassLoader");if(failed(env)||!cls)return;
    jmethodID sys=env->GetStaticMethodID(cls,"getSystemClassLoader","()Ljava/lang/ClassLoader;");if(failed(env)||!sys)return;
    jobject parent=env->CallStaticObjectMethod(cls,sys);if(failed(env)||!parent)return;
    jclass plc=env->FindClass("dalvik/system/PathClassLoader");if(failed(env)||!plc)return;
    jmethodID ctor=env->GetMethodID(plc,"<init>","(Ljava/lang/String;Ljava/lang/ClassLoader;)V");if(failed(env)||!ctor)return;
    jstring p=env->NewStringUTF(apk.c_str());if(failed(env)||!p)return;
    jobject loader=env->NewObject(plc,ctor,p,parent);if(failed(env)||!loader)return;
    jclass entry=tcqt::load_class_from_loader(env,loader,"me.teble.xposed.autodaily.zygisk.ZygiskEntry");
    if(!entry||failed(env)||!tcqt::register_entry_natives(env,loader)){failed(env);log("entry registration failed");return;}
    jmethodID init=env->GetStaticMethodID(entry,"init","(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)V");if(failed(env)||!init)return;
    jstring proc=env->NewStringUTF(process.c_str());if(failed(env)||!proc)return;
    jstring dir=env->NewStringUTF(data.c_str());if(failed(env)||!dir)return;
    env->CallStaticVoidMethod(entry,init,proc,dir,p,static_cast<jboolean>(trace ? JNI_TRUE : JNI_FALSE));
    if(failed(env))log("Java bootstrap exception");else log("Java bootstrap returned");
}
class XaModule final: public zygisk::ModuleBase {
    zygisk::Api* api=nullptr;JNIEnv* env=nullptr;
    std::vector<uint8_t> payload;std::string process,data;
    bool debug=false; bool trace=false; int user=0;
public:
    void onLoad(zygisk::Api* a,JNIEnv* e) override {api=a;env=e;}
    void preAppSpecialize(zygisk::AppSpecializeArgs* args) override {
        auto skip=[&]{payload.clear();api->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);};
        try{
            process=text(env,args->nice_name);data=text(env,args->app_data_dir);
            char sdk[PROP_VALUE_MAX]{};__system_property_get("ro.build.version.sdk",sdk);
            const char* marker=xa::scope_marker(process);
            if(failed(env)||!marker||data.empty()||std::atoi(sdk)<28){skip();return;}
            int dir=api->getModuleDir();if(dir<0){log("module directory unavailable");skip();return;}
            struct stat st{};
            if(args->uid<0){close(dir);skip();return;}
            user=args->uid/100000;
            const std::string flag=user==0?std::string(marker):"user_"+std::to_string(user)+"_enable_"+std::string(marker+8);
            int status=fstatat(dir,flag.c_str(),&st,AT_SYMLINK_NOFOLLOW);
            if(user==0?(status==0||errno!=ENOENT):(status!=0||!S_ISREG(st.st_mode))){close(dir);skip();return;}
            debug=fstatat(dir,"debug.enable",&st,AT_SYMLINK_NOFOLLOW)==0&&S_ISREG(st.st_mode);
            trace=fstatat(dir,"trace.enable",&st,AT_SYMLINK_NOFOLLOW)==0&&S_ISREG(st.st_mode);
            int fd=openat(dir,"payload.apk",O_RDONLY|O_CLOEXEC|O_NOFOLLOW);close(dir);
            if(fd<0){log("payload unavailable");skip();return;}
            bool ok=false;try{ok=read_payload(fd,payload);}catch(...){ok=false;}close(fd);
            if(!ok){log("payload read failed");skip();}
        }catch(...){failed(env);skip();}
    }
    void postAppSpecialize(const zygisk::AppSpecializeArgs*) override {
        if(payload.empty())return;
        try{
            tcqt::log_file_init(data+"/xa-zygisk-logs",process,debug);
            tcqt::tcqt_log_write(ANDROID_LOG_INFO,"startup process=%s user=%d debug=%d",process.c_str(),user,debug);
            std::string apk;
            if(save_payload(data,payload,apk)){std::vector<uint8_t>().swap(payload);bootstrap(env,process,data,apk,trace);}
            else log("payload cache write failed");
        }catch(...){failed(env);log("native bootstrap failed");}
        std::vector<uint8_t>().swap(payload);
    }
    void preServerSpecialize(zygisk::ServerSpecializeArgs*) override {api->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);}
};
}
REGISTER_ZYGISK_MODULE(XaModule)
