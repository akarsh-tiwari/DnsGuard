cmake_minimum_required(VERSION 3.22.1)
project(dnsguard_native VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    dnsguard_native
    SHARED
    src/packet_parser.c
    src/ring_buffer_engine.cpp
    src/jni_bridge.cpp
)

target_include_directories(
    dnsguard_native
    PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_options(
    dnsguard_native
    PRIVATE
    -O3
    -Wall
    -Wextra
    -fvisibility=hidden
)

if(ANDROID)
    find_library(log-lib log)
    target_link_libraries(dnsguard_native ${log-lib})
endif()
