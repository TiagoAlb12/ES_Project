import React, { useState, useRef, useEffect } from "react";
import { MessageCircle, Send, X } from "lucide-react";
import { Card } from "./ui/card";
import { Input } from "./ui/input";
import { Button } from "./ui/button";
import { ScrollArea } from "./ui/scroll-area";
import { useAuth } from "../hooks/useAuth";

export default function ChatbotWidget() {
  const { isAdmin, token, user } = useAuth(); 
  const [chatEnabled, setChatEnabled] = useState(false);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([
    { sender: "bot", text: "Hello! I'm the VPMS assistant. How can I help you?" }
  ]);
  const [input, setInput] = useState("");
  const messagesEndRef = useRef(null);

  useEffect(() => {
    const checkChatEnabled = async () => {
      try {
        const headers = {
          'Content-Type': 'application/json',
        };

        if (token) {
          headers['Authorization'] = `Bearer ${token}`;
        }

        const response = await fetch('/api/assistant/status', {
          headers,
        });

        if (response.ok) {
          const data = await response.json();
          setChatEnabled(data.enabled);
        } else if (response.status === 401) {
        
          console.log('User not authenticated, checking anonymous access');
          setChatEnabled(true);
        } else {
          console.error('Failed to check chat status');
          setChatEnabled(false);
        }
      } catch (error) {
        console.error('Error checking chat status:', error);
        setChatEnabled(true);
      } finally {
        setLoading(false);
      }
    };

    checkChatEnabled();
  }, [token]);

  useEffect(() => {
    if (messagesEndRef.current) {
      messagesEndRef.current.scrollIntoView({ behavior: "smooth" });
    }
  }, [messages]);

  const sendMessage = async () => {
    if (!input.trim()) return;

    const userMsg = input;
    setInput("");

    setMessages((prev) => [...prev, { sender: "user", text: userMsg }]);

    const url = `/api/assistant/message`;

    try {
      const headers = {
        "Content-Type": "application/json",
      };

      if (token) {
        headers["Authorization"] = `Bearer ${token}`;
      }

      const response = await fetch(url, {
        method: "POST",
        headers,
        body: JSON.stringify({ message: userMsg }),
      });

      if (response.status === 403) {
        const errorData = await response.json();
        setMessages((prev) => [
          ...prev,
          { sender: "bot", text: "Chat feature is currently unavailable. Please try again later." },
        ]);
        setChatEnabled(false);
        return;
      }

      if (response.status === 401) {
        setMessages((prev) => [
          ...prev,
          { sender: "bot", text: "Please log in to use the chat feature." },
        ]);
        return;
      }

      if (!response.ok) {
        throw new Error(`HTTP error! status: ${response.status}`);
      }

      const data = await response.json();

      setMessages((prev) => [
        ...prev,
        { sender: "bot", text: data.reply },
      ]);
    } catch (err) {
      console.error('Error sending message:', err);
      setMessages((prev) => [
        ...prev,
        { sender: "bot", text: "An error occurred while contacting the assistant." },
      ]);
    }
  };

  if (user && isAdmin && isAdmin()) {
    return null;
  }

  if (loading) {
    return null;
  }

  if (!chatEnabled) {
    return null;
  }

  return (
    <>
      <button
        onClick={() => setOpen(true)}
        className="fixed bottom-6 right-6 z-99999 bg-blue-600 hover:bg-blue-700 text-white rounded-full p-4 shadow-xl transition-all"
      >
        <MessageCircle className="w-7 h-7" />
      </button>

      {open && (
        <div className="fixed bottom-6 right-6 z-100000 w-96 animate-in fade-in zoom-in duration-200">
          <Card className="shadow-2xl border border-gray-300 rounded-xl flex flex-col h-[500px]">
            <div className="bg-blue-600 text-white px-4 py-3 rounded-t-xl flex justify-between items-center">
              <h2 className="font-semibold">VPMS Assistant</h2>
              <button onClick={() => setOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>

            <ScrollArea className="p-4 h-[380px]">
              <div className="space-y-4">
                {messages.map((msg, i) => (
                  <div
                    key={i}
                    className={`max-w-[80%] px-4 py-2 rounded-lg text-sm shadow 
                        ${
                          msg.sender === "user"
                            ? "bg-blue-600 text-white ml-auto"
                            : "bg-gray-100 text-gray-800"
                        }
                    `}
                  >
                    {msg.text}
                  </div>
                ))}
                <div ref={messagesEndRef}></div>
              </div>
            </ScrollArea>

            <div className="p-3 border-t flex gap-2">
              <Input
                placeholder="Escreve aqui..."
                value={input}
                onChange={(e) => setInput(e.target.value)}
                onKeyDown={(e) => e.key === "Enter" && sendMessage()}
                className="flex-1"
              />
              <Button onClick={sendMessage} className="bg-blue-600 hover:bg-blue-700">
                <Send className="w-4 h-4" />
              </Button>
            </div>
          </Card>
        </div>
      )}
    </>
  );
}