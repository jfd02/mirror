# Shared by the Mirror launcher and build helpers.
mirror_env="${XDG_CONFIG_HOME:-$HOME/.config}/mirror/env"
if [[ -f "$mirror_env" ]]; then
    source "$mirror_env"
fi
