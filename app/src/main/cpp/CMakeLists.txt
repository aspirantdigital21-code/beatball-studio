cmake_minimum_required(VERSION 3.22.1)
project(beatball_soundfont LANGUAGES CXX)
add_library(beatball_soundfont SHARED soundfont_jni.cpp)
target_compile_features(beatball_soundfont PRIVATE cxx_std_17)
target_compile_options(beatball_soundfont PRIVATE -Wall -Wextra)

# Native library is compatible with Android 16 KiB page-size devices.
target_link_options(beatball_soundfont PRIVATE "-Wl,-z,max-page-size=16384")
