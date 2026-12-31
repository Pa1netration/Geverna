cmake_minimum_required(VERSION 3.22.1)
project(geverna_probe LANGUAGES C CXX)
add_library(geverna_probe SHARED probe.c)
# Keep the C probe unchanged but link the shared NDK C++ runtime required by DJL.
set_target_properties(geverna_probe PROPERTIES LINKER_LANGUAGE CXX)
target_link_options(geverna_probe PRIVATE "-Wl,--no-as-needed")
target_compile_options(geverna_probe PRIVATE -Wall -Wextra -Werror)
