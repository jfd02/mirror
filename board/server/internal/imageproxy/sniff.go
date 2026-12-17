package imageproxy

import (
	"bytes"
	"encoding/xml"
	"io"
	"net/http"
	"strings"
)

const svg = "image/svg+xml"

// DetectContentType recognizes raster signatures but identifies SVG as text.
// Accept XML only with a single SVG root in the SVG namespace and no DTD.
func sniff(body []byte) string {
	kind := http.DetectContentType(body)
	if strings.HasPrefix(kind, "image/") {
		return kind
	}
	if !strings.HasPrefix(kind, "text/") {
		return ""
	}
	d := xml.NewDecoder(bytes.NewReader(body))
	depth := 0
	root := false
	for {
		token, err := d.Token()
		if err == io.EOF && root && depth == 0 {
			return svg
		}
		if err != nil {
			return ""
		}
		switch v := token.(type) {
		case xml.StartElement:
			if depth == 0 {
				if root || v.Name.Local != "svg" || v.Name.Space != "http://www.w3.org/2000/svg" {
					return ""
				}
				root = true
			}
			depth++
		case xml.EndElement:
			depth--
		case xml.Directive:
			return ""
		case xml.CharData:
			if depth == 0 && len(bytes.TrimSpace(v)) > 0 {
				return ""
			}
		}
	}
}
