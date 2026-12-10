#!/data/data/com.termux/files/usr/bin/bash
set -e
pkg install -y gh termux-api
termux-setup-storage
gh auth login
