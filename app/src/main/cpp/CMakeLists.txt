cmake_minimum_required(VERSION 3.22.1)
project(geverna_probe LANGUAGES C)
add_library(geverna_probe SHARED probe.c)
target_compile_options(geverna_probe PRIVATE -Wall -Wextra -Werror)
