package rpc

import (
	"regexp"

	v1 "designcanvas/server/gen/designcanvas/v1"
)

var localeTag = regexp.MustCompile("^[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8})*$")

// Empty fields keep older clients and stored viewport samples valid.
func validSettings(v *v1.Viewport) bool {
	switch v.Device {
	case "", "declared", "small", "phone", "foldable", "tablet":
	default:
		return false
	}
	switch v.FontScale {
	case "", "1.0", "1.3", "1.5", "2.0":
	default:
		return false
	}
	return v.Locale == "" || v.Locale == "declared" || (len(v.Locale) <= 64 && localeTag.MatchString(v.Locale))
}
